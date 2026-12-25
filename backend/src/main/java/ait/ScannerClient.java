package ait;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;

class ScannerClient {

  static void inspect(String host, int port, byte[] bytes) throws IOException {
    try (Socket s = new Socket()) {
      s.connect(new InetSocketAddress(host, port), 3000);
      s.setSoTimeout(15000);
      var out = new DataOutputStream(s.getOutputStream());
      out.writeBytes("zINSTREAM\0");
      for (int i = 0; i < bytes.length; i += 8192) {
        int n = Math.min(8192, bytes.length - i);
        out.writeInt(n);
        out.write(bytes, i, n);
      }
      out.writeInt(0);
      out.flush();
      var in = s.getInputStream();
      var reply = new ByteArrayOutputStream();
      for (int i = 0; i < 1024; i++) {
        int c = in.read();
        if (c < 0) break;
        if (
          c == 0 &&
          reply.toString(StandardCharsets.US_ASCII).equals("stream: OK")
        ) return;
        if (c == 0) break;
        reply.write(c);
      }
      throw new IOException("File scan failed");
    }
  }
}
