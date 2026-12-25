package ait;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.*;
import java.net.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

class IntegrationTest {

  @Test
  void channelsDoNotSendByDefault() throws Exception {
    var env = new MockEnvironment()
      .withProperty("AIT_MAIL_FROM", "test@example.invalid")
      .withProperty("WA_TEMPLATE", "followup")
      .withProperty("WA_VERSION", "v27.0")
      .withProperty("WA_TOKEN", "fixture")
      .withProperty("WA_LANGUAGE", "en_US")
      .withProperty("WA_PHONE_ID", "100");
    var json = new ObjectMapper();
    var off = new Delivery(env, json);
    assertFalse(off.email());
    assertFalse(off.whatsapp());
    env.setProperty("AIT_SEND_ENABLED", "true");
    var client = new Delivery(env, json);
    assertTrue(client.email());
    assertTrue(client.whatsapp());
    var d = new Sales.Deal();
    d.phone = "9000000000";
    d.email = "to@example.invalid";
    assertEquals(
      "https://graph.facebook.com/v27.0/100/messages",
      client.message(d).uri().toString()
    );
    assertEquals(
      d.email,
      client.mail(d, "Hello").destination().toAddresses().get(0)
    );
    assertFalse(json.writeValueAsString(client.options()).contains("fixture"));
    env.setActiveProfiles("demo");
    assertFalse(new Delivery(env, json).email());
  }

  @Test
  void scannerFailsClosed() throws Exception {
    for (String result : new String[] {
      "stream: OK",
      "stream: rejected FOUND",
      "UNKNOWN",
    }) {
      try (
        var socket = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))
      ) {
        socket.setSoTimeout(5000);
        var responder = CompletableFuture.runAsync(() -> {
          try (var c = socket.accept()) {
            var input = new DataInputStream(c.getInputStream());
            assertEquals("zINSTREAM\0", new String(input.readNBytes(10)));
            int size = 0;
            for (int n; (n = input.readInt()) > 0; ) {
              input.skipNBytes(n);
              size += n;
            }
            assertEquals(17000, size);
            c.getOutputStream().write((result + "\0").getBytes());
          } catch (Exception ex) {
            throw new RuntimeException(ex);
          }
        });
        if (result.equals("stream: OK")) ScannerClient.inspect(
          "127.0.0.1",
          socket.getLocalPort(),
          new byte[17000]
        );
        else assertThrows(IOException.class, () ->
          ScannerClient.inspect(
            "127.0.0.1",
            socket.getLocalPort(),
            new byte[17000]
          )
        );
        responder.get(6, TimeUnit.SECONDS);
      }
    }
  }
}
