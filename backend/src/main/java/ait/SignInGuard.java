package ait;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

class SignInGuard extends OncePerRequestFilter {

  final JdbcTemplate db;
  final Map<String, Deque<Long>> hits = new HashMap<>();

  SignInGuard(JdbcTemplate db) {
    this.db = db;
  }

  synchronized boolean busy(String key) {
    long now = System.currentTimeMillis();
    hits.values().forEach(q -> {
      while (!q.isEmpty() && q.peekFirst() < now - 60000) q.removeFirst();
    });
    hits.values().removeIf(Deque::isEmpty);
    if (hits.size() > 5000) return true;
    var q = hits.computeIfAbsent(key, k -> new ArrayDeque<>());
    if (q.size() >= 15) return true;
    q.addLast(now);
    return false;
  }

  int generation(String login) {
    return db.queryForObject(
      "select generation from staff where login=?",
      Integer.class,
      login
    );
  }

  protected void doFilterInternal(
    HttpServletRequest req,
    HttpServletResponse res,
    FilterChain chain
  ) throws ServletException, IOException {
    if (
      req.getServletPath().equals("/login") &&
      req.getMethod().equals("POST") &&
      busy(req.getRemoteAddr())
    ) {
      res.setStatus(429);
      return;
    }
    var auth = SecurityContextHolder.getContext().getAuthentication();
    if (
      auth != null &&
      auth.isAuthenticated() &&
      req.getServletPath().startsWith("/api/")
    ) {
      var session = req.getSession(false);
      if (
        session == null ||
        !Objects.equals(
          session.getAttribute("aitGeneration"),
          generation(auth.getName())
        )
      ) {
        if (session != null) session.invalidate();
        SecurityContextHolder.clearContext();
        res.setStatus(401);
        return;
      }
    }
    chain.doFilter(req, res);
  }
}
