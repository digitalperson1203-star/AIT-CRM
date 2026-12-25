package ait;

import java.net.URI;
import java.nio.file.*;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;

@Component
class FilesStore {

  final boolean demo;
  final String bucket, scanner;
  final S3Client s3;
  final Path root = Path.of("data", "documents");

  FilesStore(Environment env) {
    demo = env.matchesProfiles("demo");
    scanner = env.getProperty("CLAMD_HOST", "");
    bucket = env.getProperty("AIT_BUCKET", "");
    String url = env.getProperty("AIT_S3_ENDPOINT", "");
    if (demo || bucket.isBlank()) s3 = null;
    else {
      var builder = S3Client.builder();
      if (!url.isBlank()) builder
        .endpointOverride(URI.create(url))
        .forcePathStyle(true);
      s3 = builder.build();
    }
  }

  boolean ready() {
    return demo || (s3 != null && !scanner.isBlank());
  }

  void put(String id, byte[] bytes) throws Exception {
    Sales.check(
      ready() &&
        bytes.length > 5 &&
        new String(
          bytes,
          0,
          5,
          java.nio.charset.StandardCharsets.US_ASCII
        ).equals("%PDF-"),
      "PDF storage unavailable or invalid file."
    );
    if (!demo) try {
      ScannerClient.inspect(scanner, 3310, bytes);
    } catch (java.io.IOException ex) {
      throw new org.springframework.web.server.ResponseStatusException(
        org.springframework.http.HttpStatus.UNPROCESSABLE_ENTITY,
        "Upload blocked. The scanner did not confirm a clean PDF."
      );
    }
    if (demo) {
      Files.createDirectories(root);
      Files.write(root.resolve(id), bytes, StandardOpenOption.CREATE_NEW);
    } else s3.putObject(
      b -> b.bucket(bucket).key("sales/" + id),
      RequestBody.fromBytes(bytes)
    );
  }

  byte[] get(String id) throws Exception {
    if (demo) return Files.readAllBytes(root.resolve(id));
    return s3
      .getObjectAsBytes(b -> b.bucket(bucket).key("sales/" + id))
      .asByteArray();
  }
}
