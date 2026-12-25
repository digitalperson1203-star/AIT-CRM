package ait;

import static org.springframework.http.HttpStatus.*;

import com.fasterxml.jackson.databind.*;
import java.math.*;
import java.security.Principal;
import java.time.*;
import java.util.*;
import org.springframework.boot.*;
import org.springframework.core.env.Environment;
import org.springframework.dao.*;
import org.springframework.http.*;
import org.springframework.jdbc.core.*;
import org.springframework.security.crypto.bcrypt.*;
import org.springframework.transaction.annotation.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
@org.springframework.core.annotation.Order(1)
public class Sales implements ApplicationRunner {

  final JdbcTemplate db;
  final ObjectMapper json;
  final BCryptPasswordEncoder encoder;
  final Environment env;
  final FilesStore store;

  @org.springframework.beans.factory.annotation.Autowired
  ServiceFlow bridge;

  @org.springframework.beans.factory.annotation.Autowired
  Delivery delivery;

  @org.springframework.beans.factory.annotation.Autowired
  org.springframework.transaction.PlatformTransactionManager transactions;

  Sales(
    JdbcTemplate d,
    ObjectMapper j,
    BCryptPasswordEncoder e,
    Environment config,
    FilesStore s
  ) {
    db = d;
    json = j;
    encoder = e;
    env = config;
    store = s;
  }

  static final List<String> jobs = List.of(
    "Admin",
    "Head",
    "Manager",
    "Executive",
    "Engineer",
    "Accounts"
  );
  static final List<String> stages = List.of(
    "Enquiry",
    "Qualified",
    "Site visit",
    "Proposal",
    "Negotiation",
    "Ordered",
    "Installed",
    "AMC",
    "Lost"
  );
  static final ZoneId zone = ZoneId.of("Asia/Kolkata");

  static LocalDate today() {
    return LocalDate.now(zone);
  }

  record Staff(String login, String name, String job, boolean enabled) {
    boolean lead() {
      return jobs.indexOf(job) >= 0 && jobs.indexOf(job) < 3;
    }

    boolean sell() {
      return lead() || job.equals("Executive");
    }

    boolean tech() {
      return lead() || job.equals("Engineer");
    }

    boolean cash() {
      return lead() || job.equals("Accounts");
    }

    boolean sees(Deal d) {
      return (
        lead() ||
        (job.equals("Executive") && login.equals(d.owner)) ||
        (job.equals("Engineer") && d.stage >= 2 && d.stage <= 7) ||
        (job.equals("Accounts") && d.stage >= 5 && d.stage <= 7)
      );
    }
  }

  record Line(String product, int qty, BigDecimal rate) {}

  record Quote(
    List<Line> items,
    int discount,
    int gst,
    BigDecimal total,
    String author,
    String approved,
    String date
  ) {}

  record Receipt(BigDecimal amount, String reference, String date) {}

  record Event(String actor, String text, String at) {}

  record FileRef(String id, String name) {}

  public static class Deal {

    public String id,
      name,
      contact,
      phone,
      email,
      city,
      solution,
      owner,
      source,
      next,
      notes = "",
      reason = "",
      ticket = "",
      address = "",
      visit = "",
      ordered = "",
      created,
      renewal = "";
    public LocalDate due;
    public int rev, stage;
    public BigDecimal value;
    public List<Quote> quotes = new ArrayList<>();
    public List<Receipt> payments = new ArrayList<>();
    public List<Event> history = new ArrayList<>();
    public List<FileRef> files = new ArrayList<>();

    void log(String who, String what) {
      history.add(new Event(who, what, Instant.now().toString()));
    }

    Quote latest() {
      return quotes.isEmpty() ? null : quotes.get(quotes.size() - 1);
    }

    boolean approved() {
      return latest() != null && !latest().approved().isEmpty();
    }
  }

  record Change(
    String id,
    int rev,
    String command,
    String name,
    String contact,
    String phone,
    String email,
    String city,
    String solution,
    String owner,
    String source,
    String next,
    String notes,
    String address,
    String visit,
    LocalDate due,
    BigDecimal value,
    int stage,
    List<Line> items,
    int discount,
    int gst,
    String text
  ) {}

  record UserInput(
    String login,
    String name,
    String job,
    String password,
    boolean enabled
  ) {}

  record Target(String login, String period, long amount) {}

  static void check(boolean ok, String message) {
    if (!ok) throw new ResponseStatusException(BAD_REQUEST, message);
  }

  static void allow(boolean ok) {
    if (!ok) throw new ResponseStatusException(
      FORBIDDEN,
      "This action is outside your role."
    );
  }

  static String trim(String s, int max) {
    s = s == null ? "" : s.strip();
    check(s.length() <= max, "Field too long");
    return s;
  }

  static String required(String s, int max) {
    String v = trim(s, max);
    check(!v.isEmpty(), "Complete the required fields.");
    return v;
  }

  static BigDecimal price(BigDecimal n) {
    check(
      n != null &&
        n.signum() > 0 &&
        n.scale() <= 2 &&
        n.compareTo(new BigDecimal("99999999999")) <= 0,
      "Enter a positive amount with up to two decimals."
    );
    return n;
  }

  static String uuid() {
    return UUID.randomUUID().toString();
  }

  @ExceptionHandler(ResponseStatusException.class)
  ResponseEntity<?> error(ResponseStatusException e) {
    return ResponseEntity.status(e.getStatusCode()).body(
      Map.of("error", e.getReason())
    );
  }

  @ExceptionHandler(DuplicateKeyException.class)
  ResponseEntity<?> duplicate() {
    return ResponseEntity.status(409).body(
      Map.of("error", "Duplicate project and phone or existing login.")
    );
  }

  List<Staff> team() {
    return db.query("select * from staff order by login", (r, i) ->
      new Staff(
        r.getString("login"),
        r.getString("display_name"),
        r.getString("job"),
        r.getBoolean("enabled")
      )
    );
  }

  Staff me(Principal p) {
    return team()
      .stream()
      .filter(s -> s.enabled && s.login.equals(p.getName()))
      .findFirst()
      .orElseThrow(() ->
        new ResponseStatusException(FORBIDDEN, "Inactive account")
      );
  }

  Deal read(String text) {
    try {
      return json.readValue(text, Deal.class);
    } catch (Exception e) {
      throw new IllegalStateException(e);
    }
  }

  List<Deal> page(Staff u, String after) {
    String scope = switch (u.job) {
      case "Admin", "Head", "Manager" -> "1=1";
      case "Executive" -> "owner=?";
      case "Engineer" -> "stage between 2 and 7";
      case "Accounts" -> "stage between 5 and 7";
      default -> "1=0";
    };
    Object[] args = u.job.equals("Executive")
      ? new Object[] { after, u.login }
      : new Object[] { after };
    return db
      .query(
        "select payload from deals where id>? and " +
          scope +
          " order by id limit 200",
        (r, i) -> read(r.getString(1)),
        args
      )
      .stream()
      .filter(u::sees)
      .toList();
  }

  @GetMapping("/more")
  List<Deal> more(Principal p, @RequestParam String after) {
    return page(me(p), after);
  }

  Deal load(String id, int rev, Staff u) {
    var rows = db.query(
      "select payload from deals where id=? for update",
      (r, i) -> read(r.getString(1)),
      id
    );
    if (rows.isEmpty()) throw new ResponseStatusException(
      NOT_FOUND,
      "Deal missing"
    );
    Deal d = rows.get(0);
    allow(u.sees(d));
    if (rev != d.rev) throw new ResponseStatusException(
      CONFLICT,
      "Record changed. Close and refresh before editing."
    );
    return d;
  }

  void audit(String who, String event) {
    db.update("insert into audit(actor,event) values (?,?)", who, event);
  }

  void save(Deal d, String who, String action) {
    d.log(who, action);
    d.rev++;
    String key =
      d.phone + ":" + d.name.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
    try {
      String payload = json.writeValueAsString(d);
      if (d.rev == 1) db.update(
        "insert into deals(stage,rev,owner,identity_key,payload,id) values(?,?,?,?,?,?)",
        d.stage,
        d.rev,
        d.owner,
        key,
        payload,
        d.id
      );
      else db.update(
        "update deals set stage=?,rev=?,owner=?,identity_key=?,payload=? where id=?",
        d.stage,
        d.rev,
        d.owner,
        key,
        payload,
        d.id
      );
      audit(
        who,
        action.substring(0, Math.min(160, action.length())) + " • " + d.id
      );
    } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
      throw new IllegalStateException(e);
    }
  }

  @GetMapping("/workspace")
  Object workspace(Principal p) {
    Staff u = me(p);
    var visible = page(u, "");
    var targets = db
      .query("select * from targets", (r, i) ->
        new Target(
          r.getString("login"),
          r.getString("period"),
          r.getLong("amount")
        )
      )
      .stream()
      .filter(t -> u.lead() || t.login.equals(u.login))
      .toList();
    return Map.of(
      "me",
      u,
      "team",
      team(),
      "deals",
      visible,
      "targets",
      targets,
      "delivery",
      delivery.options(),
      "connector",
      bridge.enabled(),
      "storage",
      store.ready(),
      "service",
      env.getProperty("SERVICE_URL", ""),
      "audit",
      u.job.equals("Admin")
        ? db.queryForList(
            "select actor,event,happened from audit order by id desc limit 100"
          )
        : List.of()
    );
  }

  @PostMapping("/team")
  @Transactional
  void staff(Principal p, @RequestBody UserInput a) {
    Staff u = me(p);
    allow(u.job.equals("Admin"));
    check(
      a.login != null &&
        a.login.matches("[a-z][a-z0-9._-]{2,49}") &&
        jobs.contains(a.job),
      "Invalid login or role"
    );
    check(
      !u.login.equals(a.login) || (a.enabled && a.job.equals("Admin")),
      "Keep your administrator account active."
    );
    String name = required(a.name, 80);
    String pw = trim(a.password, 72);
    check(
      pw.isEmpty() ||
        (pw.length() >= 14 &&
          pw.getBytes(java.nio.charset.StandardCharsets.UTF_8).length <= 72),
      "Use 14–72 password bytes."
    );
    if (
      db.update(
        "update staff set generation=generation+1,display_name=?,job=?,enabled=? where login=?",
        name,
        a.job,
        a.enabled,
        a.login
      ) == 0
    ) {
      check(!pw.isEmpty(), "Set an initial password.");
      add(a.login, name, a.job, encoder.encode(pw));
      db.update("update staff set enabled=? where login=?", a.enabled, a.login);
    } else if (!pw.isEmpty()) db.update(
      "update staff set secret=? where login=?",
      encoder.encode(pw),
      a.login
    );
    audit(
      u.login,
      "Account " + a.login + " • " + a.job + " • active " + a.enabled
    );
  }

  void add(String login, String name, String role, String hash) {
    db.update(
      "insert into staff(login,display_name,job,secret) values(?,?,?,?)",
      login,
      name,
      role,
      hash
    );
  }

  @PostMapping("/target")
  @Transactional
  void target(Principal p, @RequestBody Target t) {
    Staff u = me(p);
    allow(u.lead());
    check(
      t.amount > 0 &&
        t.amount <= 99999999999L &&
        t.period != null &&
        t.period.matches("[0-9]{4}-(0[1-9]|1[012])") &&
        team()
          .stream()
          .anyMatch(s -> s.login.equals(t.login) && s.sell()),
      "Check target and seller"
    );
    db.update(
      "delete from targets where login=? and period=?",
      t.login,
      t.period
    );
    db.update(
      "insert into targets(login,period,amount) values(?,?,?)",
      t.login,
      t.period,
      t.amount
    );
    audit(u.login, "Target " + t.login + " " + t.period + " " + t.amount);
  }

  record Outbound(
    String id,
    int rev,
    String channel,
    String body,
    boolean consent
  ) {}

  @PostMapping("/send")
  @Transactional
  void send(Principal p, @RequestBody Outbound a) {
    Staff u = me(p);
    allow(u.sell() && a.consent);
    Deal d = load(a.id, a.rev, u);
    boolean mail = "Email".equals(a.channel);
    check(
      mail
        ? delivery.email() && !d.email.isBlank()
        : "WhatsApp".equals(a.channel) &&
            delivery.whatsapp() &&
            d.phone.matches("[6-9][0-9]{9}"),
      "Channel or recipient unavailable."
    );
    String content = mail ? required(a.body, 4000) : delivery.template;
    var tx = new org.springframework.transaction.support.TransactionTemplate(
      transactions
    );
    tx.setPropagationBehavior(
      org.springframework.transaction.TransactionDefinition.PROPAGATION_REQUIRES_NEW
    );
    try {
      tx.executeWithoutResult(status ->
        db.update(
          "insert into submissions(deal_id,rev,channel,actor) values(?,?,?,?)",
          d.id,
          d.rev,
          a.channel,
          u.login
        )
      );
    } catch (DuplicateKeyException e) {
      throw new ResponseStatusException(
        CONFLICT,
        "Already attempted. Check provider history before retrying."
      );
    }
    String result;
    try {
      result = required(delivery.send(a.channel, d, content), 300);
    } catch (Exception e) {
      throw new ResponseStatusException(
        BAD_GATEWAY,
        "Provider acceptance unknown. Check provider history before retrying."
      );
    }
    db.update(
      "update submissions set provider_id=? where deal_id=? and rev=? and channel=?",
      result,
      d.id,
      d.rev,
      a.channel
    );
    save(d, u.login, a.channel + " submitted with consent • " + result);
  }

  @PostMapping("/change")
  @Transactional
  void change(Principal p, @RequestBody Change a) {
    Staff u = me(p);
    boolean fresh = a.id == null;
    check(
      a.command != null && (!fresh || a.command.equals("edit")),
      "Invalid operation"
    );
    Deal d = fresh ? new Deal() : load(a.id, a.rev, u);
    String event;
    switch (a.command) {
      case "edit" -> {
        allow(u.sell() && d.stage < 5);
        if (fresh) {
          d.id = uuid();
          d.created = today().toString();
        }
        d.name = required(a.name, 100);
        d.contact = required(a.contact, 90);
        d.phone = required(a.phone, 24)
          .replaceAll("[ ()+-]", "")
          .replaceFirst("^91(?=[0-9]{10}$)", "");
        check(
          d.phone.matches("[0-9]{10}"),
          "Use a 10-digit Indian phone number"
        );
        d.email = trim(a.email, 160);
        check(
          d.email.isEmpty() || d.email.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+"),
          "Check email"
        );
        d.city = required(a.city, 80);
        d.source = required(a.source, 50);
        d.address = trim(a.address, 300);
        d.solution = required(a.solution, 100);
        if (d.quotes.isEmpty()) d.value = price(a.value);
        if (!u.lead()) d.owner = u.login;
        else if (trim(a.owner, 64).isEmpty()) {
          Map<String, Long> counts = new HashMap<>();
          db.query(
            "select owner,count(*) from deals where stage<5 group by owner",
            r -> {
              counts.put(r.getString(1), r.getLong(2));
            }
          );
          d.owner = team()
            .stream()
            .filter(s -> s.enabled && s.job.equals("Executive"))
            .min(
              Comparator.comparingLong(s -> counts.getOrDefault(s.login, 0L))
            )
            .map(Staff::login)
            .orElse(u.login);
        } else {
          check(
            team()
              .stream()
              .anyMatch(s -> s.login.equals(a.owner) && s.enabled && s.sell()),
            "Choose an active seller"
          );
          d.owner = a.owner;
        }
        schedule(d, a);
        event =
          (fresh ? "Enquiry created" : "Details updated") + " • " + d.owner;
      }
      case "schedule" -> {
        allow(u.sell() || u.tech());
        schedule(d, a);
        event = d.next + " • " + d.due;
      }
      case "note" -> event = required(a.text, 1500);
      case "stage" -> {
        int n = a.stage;
        check(
          n >= 0 && n < stages.size() && n != d.stage,
          "Choose a different stage"
        );
        if (n <= 4 || n == 8) {
          allow(u.sell() && (d.stage < 5 || d.stage == 8));
          if (n == 8) d.reason = required(a.text, 200);
          else d.reason = "";
          if (n == 2) check(!d.visit.isEmpty(), "Schedule a visit first.");
          if (n == 3 || n == 4) check(d.approved(), "Approve a quote first.");
        } else if (n == 5) {
          allow(u.sell());
          check(
            d.stage >= 3 && d.stage < 5 && d.approved(),
            "Move an approved proposal to order."
          );
          d.ordered = today().toString();
        } else {
          allow(u.tech());
          check(d.stage == n - 1, "Complete the previous step first.");
          if (n == 6) {
            String ref = required(a.text, 100);
            check(
              d.ticket.isBlank() || d.ticket.equals(ref),
              "Use the linked service ticket."
            );
            d.ticket = ref;
          }
          if (n == 7) {
            check(
              a.due != null && a.due.isAfter(today()),
              "Choose a future renewal date"
            );
            d.renewal = a.due.toString();
            d.next = "AMC renewal";
            d.due = a.due;
          }
        }
        d.stage = n;
        event = stages.get(n) + (n == 8 ? " • " + d.reason : "");
      }
      case "quote" -> {
        allow(u.sell() && d.stage < 5);
        Quote q = quote(a.items, a.discount, a.gst, u.login);
        d.quotes.add(q);
        d.value = q.total;
        d.stage = Math.min(2, d.stage);
        event = "Quote v" + d.quotes.size() + " submitted";
      }
      case "approve" -> {
        allow(u.lead());
        Quote q = d.latest();
        check(q != null && !d.approved() && d.stage < 5, "No pending quote");
        allow(!q.author.equals(u.login) || env.matchesProfiles("demo"));
        d.quotes.set(
          d.quotes.size() - 1,
          new Quote(
            q.items,
            q.discount,
            q.gst,
            q.total,
            q.author,
            u.login,
            q.date
          )
        );
        d.stage = 3;
        event = "Quote v" + d.quotes.size() + " approved";
      }
      case "handoff" -> {
        allow(u.job.equals("Admin"));
        check(
          bridge.enabled() && d.stage == 5 && d.ticket.isBlank(),
          "Only unlinked orders can be sent."
        );
        String customer = required(a.text, 100);
        var tx =
          new org.springframework.transaction.support.TransactionTemplate(
            transactions
          );
        tx.setPropagationBehavior(
          org.springframework.transaction.TransactionDefinition.PROPAGATION_REQUIRES_NEW
        );
        try {
          tx.executeWithoutResult(status ->
            db.update(
              "insert into handoff(deal_id,actor) values(?,?)",
              d.id,
              u.login
            )
          );
        } catch (DuplicateKeyException e) {
          check(false, "Handoff already attempted. Reconcile in ServiceFlow.");
        }
        try {
          d.ticket = bridge.transfer(d, customer);
        } catch (Exception e) {
          throw new ResponseStatusException(
            BAD_GATEWAY,
            "Unconfirmed ticket. Check ServiceFlow before linking manually."
          );
        }
        event = "ServiceFlow ticket " + d.ticket;
      }
      case "pay" -> {
        allow(u.cash() && d.stage >= 5 && d.stage <= 7);
        String ref = required(a.text, 90);
        check(
          d.payments.stream().noneMatch(r -> r.reference.equalsIgnoreCase(ref)),
          "Payment reference already recorded"
        );
        check(
          d.payments
            .stream()
            .map(Receipt::amount)
            .reduce(price(a.value), BigDecimal::add)
            .compareTo(d.value) <= 0,
          "Exceeds balance"
        );
        d.payments.add(new Receipt(a.value, ref, today().toString()));
        event = "Payment ₹" + a.value + " • " + ref;
      }
      default -> throw new ResponseStatusException(
        BAD_REQUEST,
        "Unknown change"
      );
    }
    save(d, u.login, event);
  }

  void schedule(Deal d, Change a) {
    check(a.due != null, "Set a due date");
    d.due = a.due;
    d.next = required(a.next, 120);
    d.visit = trim(a.visit, 16);
    if (!d.visit.isEmpty()) try {
      LocalDateTime.parse(d.visit);
    } catch (Exception e) {
      check(false, "Invalid visit date");
    }
  }

  static Quote quote(List<Line> items, int discount, int gst, String author) {
    check(
      items != null &&
        !items.isEmpty() &&
        items.size() <= 100 &&
        discount >= 0 &&
        discount < 100 &&
        gst >= 0 &&
        gst <= 100,
      "Check items, discount and tax."
    );
    BigDecimal sum = BigDecimal.ZERO;
    for (Line l : items) {
      check(l != null && l.qty > 0 && l.qty <= 100000, "Check quantity");
      required(l.product, 100);
      sum = sum.add(price(l.rate).multiply(BigDecimal.valueOf(l.qty)));
    }
    var total = sum
      .multiply(BigDecimal.valueOf((100 - discount) * (100 + gst), 4))
      .setScale(2, RoundingMode.HALF_UP);
    return new Quote(
      items,
      discount,
      gst,
      price(total),
      author,
      "",
      today().toString()
    );
  }

  @PostMapping("/files/{id}/{rev}")
  @Transactional
  void upload(
    Principal p,
    @PathVariable String id,
    @PathVariable int rev,
    @RequestParam MultipartFile file
  ) throws Exception {
    Staff u = me(p);
    Deal d = load(id, rev, u);
    String key = uuid();
    String name = required(file.getOriginalFilename(), 120);
    check(
      name.matches("[a-zA-Z0-9 _.-]+\\.pdf"),
      "Use a PDF with a simple file name."
    );
    store.put(key, file.getBytes());
    d.files.add(new FileRef(key, name));
    save(d, u.login, "Attached " + name);
  }

  @GetMapping("/files/{id}/{key}")
  ResponseEntity<byte[]> fetch(
    Principal p,
    @PathVariable String id,
    @PathVariable String key
  ) throws Exception {
    Staff u = me(p);
    Deal d = db
      .query(
        "select payload from deals where id=?",
        (r, i) -> read(r.getString(1)),
        id
      )
      .stream()
      .filter(x -> x.id.equals(id) && u.sees(x))
      .findFirst()
      .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Missing"));
    allow(d.files.stream().anyMatch(f -> f.id.equals(key)));
    return ResponseEntity.ok()
      .header("Content-Disposition", "attachment; filename=attachment.pdf")
      .contentType(MediaType.APPLICATION_OCTET_STREAM)
      .body(store.get(key));
  }

  @Override
  @Transactional
  public void run(ApplicationArguments args) throws Exception {
    db.query("select payload from deals where stage is null", (r, i) ->
      read(r.getString(1))
    ).forEach(d ->
      db.update("update deals set stage=? where id=?", d.stage, d.id)
    );
    if (!team().isEmpty()) return;
    if (!env.matchesProfiles("demo")) {
      String pw = required(env.getProperty("AIT_ADMIN_PASSWORD"), 72);
      check(
        pw.length() >= 16 &&
          pw.getBytes(java.nio.charset.StandardCharsets.UTF_8).length <= 72,
        "Set a strong bootstrap password."
      );
      add("admin", "AIT Administrator", "Admin", encoder.encode(pw));
      return;
    }
    Demo.seed(this);
  }
}
