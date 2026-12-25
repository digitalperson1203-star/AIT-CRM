package ait;

import static ait.Sales.*;

import com.fasterxml.jackson.databind.*;
import java.net.*;
import java.net.http.*;
import java.time.*;
import java.util.*;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
class ServiceFlow {

  private final String origin, secret;
  private final ObjectMapper json;
  private final JdbcTemplate db;
  private final boolean mock;

  ServiceFlow(Environment env, ObjectMapper mapper, JdbcTemplate db) {
    this.db = db;
    json = mapper;
    origin = env.getProperty("SERVICE_URL", "").replaceAll("/+$", "");
    secret = env.getProperty("SERVICE_PASSWORD", "");
    mock =
      env.matchesProfiles("contract-test") &&
      origin.equals("http://127.0.0.1:8898");
    if (
      env.matchesProfiles("demo") && !secret.isBlank()
    ) throw new IllegalStateException(
      "Do not connect demo data to ServiceFlow."
    );
  }

  boolean enabled() {
    return (
      !secret.isBlank() &&
      (mock || origin.matches("https://[A-Za-z0-9.-]+(:[0-9]+)?"))
    );
  }

  private JsonNode post(
    HttpClient http,
    String path,
    Object payload
  ) throws Exception {
    var request = HttpRequest.newBuilder(URI.create(origin + path))
      .timeout(Duration.ofSeconds(10))
      .header("Origin", origin)
      .header("Content-Type", "application/json")
      .POST(
        HttpRequest.BodyPublishers.ofString(json.writeValueAsString(payload))
      )
      .build();
    var r = http.send(request, HttpResponse.BodyHandlers.ofString());
    if (r.statusCode() / 100 != 2) throw new java.io.IOException(
      "ServiceFlow rejected request"
    );
    return json.readTree(r.body());
  }

  String transfer(Deal d, String customer) throws Exception {
    check(
      enabled() && d.stage == 5 && d.ticket.isBlank(),
      "Use an unlinked order with a configured ServiceFlow account."
    );
    String client = required(customer, 100);
    var http = HttpClient.newBuilder()
      .connectTimeout(Duration.ofSeconds(5))
      .cookieHandler(
        new CookieManager(null, CookiePolicy.ACCEPT_ORIGINAL_SERVER)
      )
      .build();
    try {
      if (
        !post(
          http,
          "/api/auth/login",
          Map.of("role", "company", "password", secret)
        )
          .path("success")
          .asBoolean()
      ) throw new java.io.IOException();
      Map<String, Object> request = new HashMap<>();
      request.put("customerId", client);
      request.put("productName", d.solution);
      request.put(
        "problemDescription",
        "Installation for " +
          d.name +
          " • " +
          d.address +
          " " +
          d.city +
          " • CRM " +
          d.id
      );
      request.put("priority", "Medium");
      if (!d.visit.isBlank()) request.put(
        "visitDate",
        d.visit.substring(0, 10)
      );
      var response = post(http, "/api/tickets", request);
      return required(
        response.path("ticket").path("ticketNumber").asText(""),
        100
      );
    } finally {
      try {
        post(http, "/api/auth/logout", Map.of());
      } catch (Exception ignored) {}
    }
  }
}
