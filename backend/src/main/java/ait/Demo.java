package ait;

import static ait.Sales.*;

import java.math.*;
import java.time.*;
import java.util.*;

class Demo {

  static void seed(Sales s) throws Exception {
    String hash = s.encoder.encode("AIT-demo-only");
    String[] ids = {
      "arjun",
      "neha",
      "kabir",
      "meera",
      "admin",
      "head",
      "manager",
      "engineer",
      "accounts",
    };
    String[] names = {
      "Arjun Rao",
      "Neha Shah",
      "Kabir Jain",
      "Meera Patel",
      "Aditi Mehra",
      "Raj Kapoor",
      "Naina Roy",
      "Ravi Singh",
      "Asha Verma",
    };
    for (int i = 0; i < ids.length; i++) {
      s.add(
        ids[i],
        names[i],
        i < 4 ? "Executive" : jobs.get(i == 8 ? 5 : i == 7 ? 4 : i - 4),
        hash
      );
      if (i < 4) for (int m = 0; m < 3; m++) s.db.update(
        "insert into targets(login,period,amount) values(?,?,?)",
        ids[i],
        YearMonth.from(today()).minusMonths(m).toString(),
        1250000
      );
    }
    var rows = s.json.readTree(Demo.class.getResourceAsStream("/demo.json"));
    String[] more = {
      "Cedar House",
      "Milan Heights",
      "Studio Seven",
      "Orchid Court",
      "Amber Lodge",
      "Monsoon House",
      "Crescent Park",
      "Iris Studio",
      "Palm Enclave",
      "Haven Suites",
      "The Grove",
      "Reed Offices",
      "Terra Café",
      "Park Lane",
      "Veda Homes",
      "North House",
      "Vista Design",
      "Atlas Hotel",
    };
    for (int i = 0; i < rows.size() + more.length; i++) {
      var r = rows.get(i % rows.size());
      Deal d = new Deal();
      d.id = uuid();
      d.name = i < 15 ? r.get(0).asText() : more[i - 15];
      d.contact = r.get(1).asText();
      d.city = r.get(2).asText();
      d.solution = r.get(3).asText();
      d.value = r.get(4).decimalValue();
      d.owner = ids[i % 4];
      d.phone = "00000000" + (10 + i);
      d.email = "";
      d.source = List.of(
        "Referral",
        "Website",
        "Architect",
        "Showroom",
        "Campaign"
      ).get(i % 5);
      d.stage =
        i < 13 ? i % 5 : i == 14 || i == 21 || i == 28 ? 8 : (i % 3) + 5;
      d.next = List.of(
        "Discovery call",
        "Confirm scope",
        "Site survey",
        "Review proposal",
        "Discuss terms",
        "Plan installation",
        "Service check",
        "AMC renewal",
        "Closed"
      ).get(d.stage);
      d.due = today().plusDays(r.get(7).asInt() - (i % 5 == 0 ? 1 : 0));
      if (d.stage == 2) d.visit = d.due + "T11:30";
      if (d.stage >= 5 && d.stage <= 7) {
        d.ordered = today()
          .withDayOfMonth(1)
          .minusMonths((i - 13) / 3)
          .plusDays(Math.min(today().getDayOfMonth() - 1, i % 19))
          .toString();
        if (d.stage > 5) d.ticket = "SF-" + (7010 + i);
        if (d.stage == 7) {
          d.due = today().plusDays(i);
          d.renewal = d.due.toString();
        }
        if (i % 2 == 0) d.payments.add(
          new Receipt(d.value, "DEMO-" + i, d.ordered)
        );
      }
      if (d.stage == 8) d.reason = i % 2 == 0 ? "Budget" : "Timing";
      if (d.stage >= 3 && d.stage <= 7) d.quotes.add(
        new Quote(
          List.of(new Line(d.solution, 1, d.value)),
          0,
          0,
          d.value,
          d.owner,
          "manager",
          d.ordered.isEmpty() ? today().toString() : d.ordered
        )
      );
      d.created = (d.ordered.isEmpty() ? today() : LocalDate.parse(d.ordered))
        .minusDays(8 + i)
        .toString();
      s.save(d, d.owner, "Demo project • " + stages.get(d.stage));
    }
  }
}
