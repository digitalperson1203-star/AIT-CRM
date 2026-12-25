package ait;

import static ait.Sales.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.services.sesv2.SesV2Client;
import software.amazon.awssdk.services.sesv2.model.*;

@Component
class Delivery {

  final Environment env;
  final ObjectMapper json;
  final String sender, phoneId, template, language, version, token;
  final boolean active;

  Delivery(Environment env, ObjectMapper json) {
    this.env = env;
    this.json = json;
    active =
      !env.matchesProfiles("demo") &&
      "true".equals(env.getProperty("AIT_SEND_ENABLED"));
    sender = env.getProperty("AIT_MAIL_FROM", "");
    phoneId = env.getProperty("WA_PHONE_ID", "");
    template = env.getProperty("WA_TEMPLATE", "");
    language = env.getProperty("WA_LANGUAGE", "");
    version = env.getProperty("WA_VERSION", "");
    token = env.getProperty("WA_TOKEN", "");
  }

  boolean email() {
    return active && sender.matches("[^@\\s]+@[^@\\s]+");
  }

  boolean whatsapp() {
    return (
      active &&
      phoneId.matches("[0-9]+") &&
      template.matches("[a-z0-9_]+") &&
      language.matches("[a-z]{2}(_[A-Z]{2})?") &&
      version.matches("v[0-9]+\\.[0-9]+") &&
      !token.isBlank()
    );
  }

  Map<String, Object> options() {
    return Map.of(
      "email",
      email(),
      "template",
      whatsapp() ? template : "",
      "language",
      language
    );
  }

  SendEmailRequest mail(Deal d, String text) {
    return SendEmailRequest.builder()
      .fromEmailAddress(sender)
      .destination(x -> x.toAddresses(d.email))
      .content(c ->
        c.simple(s ->
          s
            .subject(t ->
              t.data("AIT World Automation • Sales follow-up").charset("UTF-8")
            )
            .body(b -> b.text(t -> t.data(text).charset("UTF-8")))
        )
      )
      .build();
  }

  HttpRequest message(Deal d) throws Exception {
    var body = Map.of(
      "messaging_product",
      "whatsapp",
      "to",
      "91" + d.phone,
      "type",
      "template",
      "template",
      Map.of("name", template, "language", Map.of("code", language))
    );
    return HttpRequest.newBuilder(
      URI.create(
        "https://graph.facebook.com/" + version + "/" + phoneId + "/messages"
      )
    )
      .timeout(Duration.ofSeconds(12))
      .header("Authorization", "Bearer " + token)
      .header("Content-Type", "application/json")
      .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)))
      .build();
  }

  String send(String channel, Deal d, String text) throws Exception {
    if (channel.equals("Email") && email()) {
      try (
        var client = SesV2Client.builder()
          .overrideConfiguration(b ->
            b
              .apiCallTimeout(Duration.ofSeconds(15))
              .retryPolicy(software.amazon.awssdk.core.retry.RetryPolicy.none())
          )
          .build()
      ) {
        return client.sendEmail(mail(d, text)).messageId();
      }
    }
    if (channel.equals("WhatsApp") && whatsapp()) {
      var res = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(5))
        .build()
        .send(message(d), HttpResponse.BodyHandlers.ofString());
      if (res.statusCode() / 100 == 2) return json
        .readTree(res.body())
        .at("/messages/0/id")
        .asText("");
    }
    throw new java.io.IOException("Provider did not acknowledge submission");
  }
}
