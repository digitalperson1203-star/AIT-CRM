package ait;

import jakarta.servlet.http.*;
import java.security.Principal;
import java.util.*;
import org.springframework.boot.*;
import org.springframework.boot.autoconfigure.*;
import org.springframework.context.annotation.*;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.*;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.bcrypt.*;
import org.springframework.security.web.*;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

@SpringBootApplication
@RestController
public class Application {

  private final Environment env;

  @org.springframework.beans.factory.annotation.Autowired
  JdbcTemplate db;

  Application(Environment env) {
    this.env = env;
  }

  public static void main(String[] args) {
    SpringApplication.run(Application.class, args);
  }

  @Bean
  BCryptPasswordEncoder password() {
    return new BCryptPasswordEncoder(12);
  }

  @Bean
  UserDetailsService staff(JdbcTemplate db) {
    return login ->
      db
        .query(
          "select * from staff where login=?",
          (r, i) ->
            (UserDetails) User.withUsername(login)
              .password(r.getString("secret"))
              .disabled(!r.getBoolean("enabled"))
              .roles(r.getString("job"))
              .build(),
          login
        )
        .stream()
        .findFirst()
        .orElseThrow(() -> new UsernameNotFoundException("Unknown user"));
  }

  @Bean
  SecurityFilterChain security(
    HttpSecurity http,
    JdbcTemplate db
  ) throws Exception {
    var guard = new SignInGuard(db);
    http.addFilterBefore(
      guard,
      org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter.class
    );
    return http
      .authorizeHttpRequests(a ->
        a
          .requestMatchers(
            "/",
            "/index.html",
            "/assets/**",
            "/logo.png",
            "/api/session",
            "/leaflet/**",
            "/ready",
            "/error"
          )
          .permitAll()
          .requestMatchers("/api/franchise", "/api/library/**", "/api/team")
          .authenticated()
          .requestMatchers("/api/**")
          .denyAll()
          .anyRequest()
          .authenticated()
      )
      .headers(h ->
        h.contentSecurityPolicy(c ->
          c.policyDirectives(
            "default-src 'self'; style-src 'self' 'unsafe-inline'; object-src 'none'; base-uri 'none'; frame-ancestors 'none'; form-action 'self'"
          )
        )
      )
      .formLogin(f ->
        f
          .loginProcessingUrl("/login")
          .successHandler((q, r, a) -> {
            q.getSession().setAttribute(
              "aitGeneration",
              guard.generation(a.getName())
            );
            r.setStatus(204);
          })
          .failureHandler((q, r, e) -> r.setStatus(401))
          .permitAll()
      )
      .exceptionHandling(e ->
        e.authenticationEntryPoint((q, r, x) -> r.setStatus(401))
      )
      .logout(l -> l.logoutSuccessHandler((q, r, a) -> r.setStatus(204)))
      .build();
  }

  @GetMapping("/ready")
  org.springframework.http.ResponseEntity<Void> ready() {
    return org.springframework.http.ResponseEntity.status(
      healthy && db.queryForObject("select 1", Integer.class) == 1 ? 200 : 503
    ).build();
  }

  private volatile boolean healthy = false;

  @org.springframework.context.event.EventListener(
    org.springframework.boot.context.event.ApplicationReadyEvent.class
  )
  void started() {
    healthy = true;
  }

  @GetMapping("/api/session")
  Map<String, Object> session(CsrfToken csrf, Principal p) {
    return Map.of(
      "token",
      csrf.getToken(),
      "user",
      p == null ? "" : p.getName(),
      "demo",
      env.matchesProfiles("demo")
    );
  }
}
