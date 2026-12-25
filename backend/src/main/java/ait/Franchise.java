package ait;

import static ait.Sales.*;

import java.security.Principal;
import java.time.*;
import java.util.*;
import org.springframework.boot.*;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@RestController
@Order(100)
public class Franchise implements ApplicationRunner {

  final Sales s;
  @org.springframework.beans.factory.annotation.Autowired org.springframework.jdbc.core.JdbcTemplate db;
  @org.springframework.beans.factory.annotation.Autowired org.springframework.core.env.Environment env;
  @org.springframework.beans.factory.annotation.Autowired com.fasterxml.jackson.databind.ObjectMapper mapper;

  Franchise(Sales sales) {
    s = sales;
  }

  static final List<String> stages = List.of(
    "New enquiry",
    "Contacted",
    "Interested",
    "Meeting",
    "Application",
    "Signed",
    "Not interested",
    "Do not contact"
  );

  record Entry(String by, String at, String text) {}

  public static class Lead {

    public String id, name, phone, city, state, business, investment, source, owner, stage, next, due, created;
    public boolean consent;
    public int rev;
    public Map<Integer,List<Entry>> corrections = new HashMap<>();
    public List<Entry> history = new ArrayList<>();
  }

  record Action(
    String id,
    int rev,
    String command,
    String name,
    String phone,
    String city,
    String state,
    String business,
    String investment,
    String source,
    String owner,
    String stage,
    String next,
    String due,
    String note,
    boolean consent,
    String created,
    Integer entryIndex,
    String correction,
    String asset
  ) {}

  record Asset(String id, String title, String kind) {}

  @ExceptionHandler(ResponseStatusException.class)
  ResponseEntity<?> error(ResponseStatusException e) {
    return ResponseEntity.status(e.getStatusCode()).body(
      Map.of("error", e.getReason())
    );
  }

  @ExceptionHandler(DuplicateKeyException.class)
  ResponseEntity<?> duplicate() {
    return ResponseEntity.status(409).body(
      Map.of(
        "error",
        "This mobile number is already registered. Search for the existing contact or ask your manager."
      )
    );
  }

  Staff user(Principal p) {
    var u = s.me(p);
    allow(u.sell());
    return u;
  }

  Lead parse(String payload) {
    try {
      return mapper.readValue(payload, Lead.class);
    } catch (Exception e) {
      throw new IllegalStateException(e);
    }
  }

  Lead get(Staff u, Action a) {
    var list = db.query(
      "select payload from prospects where id=? for update",
      (r, i) -> parse(r.getString(1)),
      a.id
    );
    check(!list.isEmpty(), "Contact not found.");
    var l = list.get(0);
    allow(u.lead() || l.owner.equals(u.login()));
    if (l.rev != a.rev) throw new ResponseStatusException(
      HttpStatus.CONFLICT,
      "Updated by a teammate. Refresh and try again."
    );
    return l;
  }

  void persist(Lead l, String actor, String event) {
    l.history.add(new Entry(actor, Instant.now().toString(), event));
    l.rev++;
    String json;
    try {
      json = mapper.writeValueAsString(l);
    } catch (Exception e) {
      throw new IllegalStateException(e);
    }
    if (l.rev == 1) db.update(
      "insert into prospects(rev,owner,phone,payload,id) values(?,?,?,?,?)",
      l.rev,
      l.owner,
      l.phone,
      json,
      l.id
    );
    else db.update(
      "update prospects set rev=?,owner=?,phone=?,payload=? where id=?",
      l.rev,
      l.owner,
      l.phone,
      json,
      l.id
    );
    s.audit(actor, "Franchise • " + l.id + " • " + l.stage);
  }

  @GetMapping("/api/franchise")
  Object workspace(Principal p, @RequestParam(defaultValue = "") String after) {
    Staff u = user(p);
    var leads = db.query(
      "select payload from prospects where id>?" +
        (u.lead() ? "" : " and owner=?") +
        " order by id limit 150",
      (r, i) -> parse(r.getString(1)),
      u.lead() ? new Object[] { after } : new Object[] { after, u.login() }
    );
    return Map.of(
      "me",
      u,
      "leads",
      leads,
      "team",
      s.team().stream().filter(Staff::sell).toList(),
      "assets",
      db.query(
        "select id,title,kind from collateral order by added desc",
        (r, i) -> new Asset(r.getString(1), r.getString(2), r.getString(3))
      ),
      "links",
      !origin().isEmpty(),
      "audit",
      u.job().equals("Admin")
        ? db.queryForList(
            "select actor,event,happened from audit where event like 'Franchise %' or event like 'Account %' order by id desc limit 80"
          )
        : List.of()
    );
  }

  String origin() {
    String host = env.getProperty("CRM_PUBLIC_ORIGIN", "");
    return !env.matchesProfiles("demo") &&
      host.matches("https://[a-zA-Z0-9.-]+")
      ? host
      : "";
  }

  void schedule(Lead l, Action a) {
    l.next = required(a.next, 120);
    l.due = required(a.due, 16);
    try {
      LocalDateTime.parse(l.due);
    } catch (Exception e) {
      check(false, "Choose a follow-up date and time in IST.");
    }
  }

  @PostMapping("/api/franchise")
  @Transactional
  Object update(Principal p, @RequestBody Action a) {
    Staff u = user(p);
    boolean fresh = a.id == null;
    check(
      a.command != null && (!fresh || a.command.equals("edit")),
      "Select a contact."
    );
    Lead l = fresh ? new Lead() : get(u, a);
    String event = "",
      url = "";
    switch (a.command) {
      case "correct" -> {
        allow(u.job().equals("Admin"));
        Integer i = a.entryIndex;
        check(i != null && i >= 0 && i < l.history.size(), "Choose a history entry.");
        l.corrections.computeIfAbsent(i, k -> new ArrayList<>())
          .add(new Entry(u.login(), Instant.now().toString(), required(a.correction, 2000)));
        event = "Corrected notes on entry #" + (i + 1);
      }
      case "edit", "adminEdit" -> {
        boolean adminEdit = "adminEdit".equals(a.command);
        if (adminEdit) {
          allow(u.job().equals("Admin"));
          check(a.stage != null && stages.contains(a.stage), "Choose an interest stage.");
          l.stage = a.stage;
          try {
            LocalDate date = LocalDate.parse(required(a.created, 10));
            check(!date.isAfter(today()), "Enquiry date cannot be in the future.");
            l.created = date.toString();
          } catch (java.time.format.DateTimeParseException e) {
            check(false, "Choose an enquiry date.");
          }
          if (stages.indexOf(l.stage) >= 5 || (a.due == null && a.next == null)) {
            l.due = l.next = "";
          } else schedule(l, a);
        }
        if (fresh) {
          l.id = uuid();
          l.created = today().toString();
          l.stage = stages.get(0);
        }
        l.name = required(a.name, 100);
        String phone = required(a.phone, 24)
          .replaceAll("[ ()+-]", "")
          .replaceFirst("^91(?=[0-9]{10}$)", "");
        check(
          phone.matches("[6-9][0-9]{9}") ||
            (env.matchesProfiles("demo") && phone.matches("0000[0-9]{6}")),
          "Use a 10-digit Indian mobile number."
        );
        check(
          !"Do not contact".equals(l.stage) || !a.consent,
          "Reopen only after renewed permission."
        );
        if (!fresh && (!a.consent || !phone.equals(l.phone))) {
          db.update("delete from leaflet_links where token in (select token from prospect_shares where prospect=?)", l.id);
        }
        l.phone = phone;
        l.consent = a.consent;
        l.city = required(a.city, 80);
        l.state = trim(a.state, 80);
        l.business = trim(a.business, 150);
        l.investment = trim(a.investment, 90);
        l.source = required(a.source, 60);
        l.owner = u.lead() ? required(a.owner, 64) : u.login();
        check(
          s
            .team()
            .stream()
            .anyMatch(
              t -> t.enabled() && t.sell() && t.login().equals(l.owner)
            ),
          "Choose an active owner."
        );
        if (fresh) schedule(l, a);
        event =
          (fresh ? "Enquiry added" : "Profile updated") +
          " · " +
          l.owner +
          " · WhatsApp " +
          (l.consent ? "allowed" : "off");
        if (adminEdit) event += " / " + l.stage + " / enquiry " + l.created +
          (l.due.isEmpty() ? " / no reminder" : " / " + l.next + " " + l.due + " IST");
      }
      case "log" -> {
        check(stages.contains(a.stage), "Invalid stage.");
        if (l.stage.equals("Do not contact") && !a.stage.equals(l.stage)) allow(
          u.lead()
        );
        l.stage = a.stage;
        if (l.stage.equals("Do not contact")) {
          l.consent = false;
          db.update(
            "delete from leaflet_links where token in (select token from prospect_shares where prospect=?)",
            l.id
          );
        }
        if (stages.indexOf(l.stage) >= 5) {
          l.due = "";
          l.next = "";
        } else schedule(l, a);
        event = required(a.source, 50) + " · " + l.stage;
      }
      case "complete" -> {
        check(!l.due.isBlank() && stages.indexOf(l.stage)<5,"No active reminder.");
        event="Completed: "+l.next+" · scheduled "+l.due.replace("T"," ")+" IST";
        if(a.due==null && a.next==null){
          l.next="";
          l.due="";
        }else{
          schedule(l,a);
          check(LocalDateTime.parse(l.due).isAfter(LocalDateTime.now(zone)),"Select a future time for the next action.");
          event+="\nNext: "+l.next+" · "+l.due.replace("T"," ")+" IST";
        }
      }
      case "snooze" -> {
        check(!l.due.isEmpty(), "No active reminder.");
        schedule(l, a);
        event = "Rescheduled";
      }
      case "share", "sent" -> {
        check(
          l.consent && !l.stage.equals("Do not contact"),
          "Confirm WhatsApp permission in the profile first."
        );
        String title = "";
        if (!trim(a.asset, 36).isBlank()) {
          var names = db.query(
            "select title from collateral where id=?",
            (r, i) -> r.getString(1),
            a.asset
          );
          check(!names.isEmpty(), "File unavailable.");
          title = " · " + names.get(0);
          if (a.command.equals("share") && !origin().isEmpty()) {
            String token = uuid();
            db.update(
              "delete from leaflet_links where expires<current_timestamp"
            );
            db.update(
              "insert into leaflet_links(token,asset,expires) values(?,?,?)",
              token,
              a.asset,
              OffsetDateTime.now().plusDays(3)
            );
            db.update(
              "insert into prospect_shares(token,prospect) values(?,?)",
              token,
              l.id
            );
            url = origin() + "/leaflet/" + token;
          }
        }
        event =
          (a.command.equals("share")
            ? "WhatsApp draft prepared"
            : "WhatsApp sent · confirmed by staff") + title;
      }
      default -> check(false, "Unknown action.");
    }
    String note = trim(a.note, 2000);
    if (
      !l.due.isBlank() && List.of("edit", "log", "snooze").contains(a.command)
    ) event += " · " + l.next + " · " + l.due.replace("T", " ") + " IST";
    persist(l, u.login(), event + (note.isEmpty() ? "" : "\n" + note));
    return Map.of("url", url, "id", l.id);
  }

  @PostMapping("/api/library")
  @Transactional
  void upload(
    Principal p,
    @RequestParam(required=false) String assetId,
    @RequestParam(required=false) MultipartFile file,
    @RequestParam String title
  ) throws Exception {
    Staff u = user(p);
    allow(u.lead());
    title = required(title, 100);
    if (assetId != null) {
      allow(u.job().equals("Admin"));
      check(db.update("update collateral set title=? where id=?", title, assetId) == 1, "Material no longer available.");
      if (file == null || file.isEmpty()) {
        s.audit(u.login(), "Library renamed " + assetId + " / " + title);
        return;
      }
    }
    check(file != null, "Choose a file.");
    byte[] b = file.getBytes();
    String kind = "";
    if (b.length > 8) {
      if (
        new String(b, 0, 5, java.nio.charset.StandardCharsets.US_ASCII).equals(
          "%PDF-"
        )
      ) kind = "application/pdf";
      if (b[0] == -1 && b[1] == -40 && b[2] == -1) kind = "image/jpeg";
      if (
        java.util.Arrays.equals(
          java.util.Arrays.copyOf(b, 8),
          new byte[] { -119, 80, 78, 71, 13, 10, 26, 10 }
        )
      ) kind = "image/png";
    }
    check(
      !kind.isEmpty() && b.length <= 5242880,
      "Choose a PDF, JPEG or PNG under 5 MB."
    );
    if (!env.matchesProfiles("demo")) {
      String host = env.getProperty("CLAMD_HOST", "");
      check(
        !host.isBlank(),
        "Configure the private file scanner before uploading."
      );
      try {
        ScannerClient.inspect(host, 3310, b);
      } catch (Exception e) {
        check(false, "The scanner could not confirm a clean file.");
      }
    }
    if (assetId != null) {
      db.update("delete from leaflet_links where asset=?", assetId);
      db.update("update collateral set kind=?,content=? where id=?", kind, b, assetId);
      s.audit(u.login(), "Library replaced " + assetId + " / " + title);
      return;
    }
    db.update(
      "insert into collateral(id,title,kind,content) values(?,?,?,?)",
      uuid(),
      required(title, 100),
      kind,
      b
    );
    s.audit(u.login(), "Franchise library added · " + title);
  }

  @PostMapping("/api/library/{id}/remove")
  @Transactional
  void remove(Principal p, @PathVariable String id) {
    Staff u = user(p);
    allow(u.lead());
    db.update("delete from collateral where id=?", id);
    s.audit(u.login(), "Franchise library removed · " + id);
  }

  @GetMapping("/api/library/{id}")
  ResponseEntity<byte[]> file(Principal p, @PathVariable String id) {
    user(p);
    return asset("select kind,content from collateral where id=?", id);
  }

  @GetMapping("/leaflet/{token}")
  ResponseEntity<byte[]> shared(@PathVariable String token) {
    check(!origin().isEmpty(), "Link unavailable.");
    return asset(
      "select c.kind,c.content from collateral c join leaflet_links l on l.asset=c.id where l.token=? and l.expires>current_timestamp",
      token
    );
  }

  ResponseEntity<byte[]> asset(String sql, String id) {
    return db
      .query(
        sql,
        (r, i) -> {
          String type = r.getString(1);
          return ResponseEntity.ok()
            .header(
              "Content-Disposition",
              (type.equals("application/pdf") ? "attachment" : "inline") +
                "; filename=AIT." +
                type.split("/")[1]
            )
            .header("Referrer-Policy", "no-referrer")
            .cacheControl(CacheControl.noStore())
            .contentType(MediaType.parseMediaType(type))
            .body(r.getBytes(2));
        },
        id
      )
      .stream()
      .findFirst()
      .orElseThrow(() ->
        new ResponseStatusException(
          HttpStatus.NOT_FOUND,
          "File or link unavailable."
        )
      );
  }

  @Override
  @Transactional
  public void run(ApplicationArguments args) {
    if (
      !env.matchesProfiles("demo") ||
      db.queryForObject("select count(*) from prospects", Integer.class) > 0
    ) return;
    String[] names = {
      "Ishita Verma",
      "Sameer Khanna",
      "Arpit Rao",
      "Nisha Kapoor",
      "Vikram Joshi",
      "Anika Shah",
      "Manish Suri",
      "Ayesha Jain",
      "Nitin Kumar",
      "Preeti Nair",
      "Rohan Garg",
      "Aman Dutta",
    };
    for (int i = 0; i < names.length; i++) {
      Lead l = new Lead();
      l.id = uuid();
      l.name = names[i];
      l.created = today()
        .minusDays(12 - i)
        .toString();
      l.phone = "00000000" + (10 + i);
      l.owner = List.of("arjun", "meera", "neha", "kabir").get(i % 4);
      l.city = List.of(
        "Jaipur",
        "Lucknow",
        "Indore",
        "Pune",
        "Surat",
        "Noida"
      ).get(i % 6);
      l.state = "";
      l.source = List.of("Website", "Referral", "Instagram", "Trade fair").get(
        i % 4
      );
      l.business = List.of(
        "Interior design",
        "Electrical retail",
        "Entrepreneur"
      ).get(i % 3);
      l.investment = i % 2 == 0 ? "Exploring options" : "To discuss";
      l.consent = i % 3 != 1;
      l.stage = stages.get(
        i < 10 ? new int[] { 2, 1, 3, 0, 2, 4, 1, 2, 0, 3 }[i] : i - 5
      );
      l.next =
        i >= 10
          ? ""
          : List.of(
              "Share company profile",
              "Call about territory",
              "Video meeting",
              "Introduction call",
              "Discuss investment",
              "Review application"
            ).get(i % 6);
      l.due =
        i >= 10
          ? ""
          : today()
              .plusDays(i < 2 ? -1 : i < 7 ? 0 : 1)
              .atTime(9 + i, 30)
              .toString();
      persist(l, l.owner, "Sample enquiry · " + l.source + " · " + l.city);
    }
  }
}

