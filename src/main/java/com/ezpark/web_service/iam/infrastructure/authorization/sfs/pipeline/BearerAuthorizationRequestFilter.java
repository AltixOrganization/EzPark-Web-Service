package com.ezpark.web_service.iam.infrastructure.authorization.sfs.pipeline;

import com.ezpark.web_service.iam.infrastructure.authorization.sfs.model.UsernamePasswordAuthenticationTokenBuilder;
import com.ezpark.web_service.iam.infrastructure.tokens.jwt.BearerTokenService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.lang.NonNull;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Bearer Authorization Request Filter.
 * <p>
 * This class is responsible for filtering requests and setting the user
 * authentication.
 * It extends the OncePerRequestFilter class.
 * </p>
 * 
 * @see OncePerRequestFilter
 */
public class BearerAuthorizationRequestFilter extends OncePerRequestFilter {

  private static final Logger LOGGER = LoggerFactory.getLogger(BearerAuthorizationRequestFilter.class);
  private final BearerTokenService tokenService;

  @Qualifier("defaultUserDetailsService")
  private final UserDetailsService userDetailsService;

  public BearerAuthorizationRequestFilter(BearerTokenService tokenService,
      UserDetailsService userDetailsService) {
    this.tokenService = tokenService;
    this.userDetailsService = userDetailsService;
  }

  /**
   * This method is responsible for filtering requests and setting the user
   * authentication.
   * 
   * @param request     The request object.
   * @param response    The response object.
   * @param filterChain The filter chain object.
   */
  @Override
  protected void doFilterInternal(@NonNull HttpServletRequest request,
      @NonNull HttpServletResponse response,
      @NonNull FilterChain filterChain)
      throws ServletException, IOException {

    String path = request.getRequestURI();
    if (path.startsWith("/api/auth/authentication/") ||
        path.startsWith("/api/v1/authentication/") ||
        path.startsWith("/authentication/")) {
      filterChain.doFilter(request, response);
      return;
    }

    try {
      String token = tokenService.getBearerTokenFrom(request);
      LOGGER.info("Token extraído: {}", token);

      if (token != null && tokenService.validateToken(token)) {
        Long userId = tokenService.getUserIdFromToken(token);
        LOGGER.info("userId desde token: {}", userId);

        var userDetails = userDetailsService.loadUserByUsername(userId.toString());

        if (userDetails == null) {
          LOGGER.error("UserDetails es NULL para userId: {}", userId);
          response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Usuario no encontrado");
          return; // No continuar
        }

        LOGGER.info("UserDetails cargado: username={}, authorities={}",
            userDetails.getUsername(), userDetails.getAuthorities());

        // Si no tiene authorities (roles), rechazar
        if (userDetails.getAuthorities() == null || userDetails.getAuthorities().isEmpty()) {
          LOGGER.error("El usuario {} no tiene roles asignados", userId);
          response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Usuario sin roles");
          return;
        }

        var authentication = UsernamePasswordAuthenticationTokenBuilder.build(userDetails, request);
        SecurityContextHolder.getContext().setAuthentication(authentication);
        LOGGER.info("Autenticación establecida en SecurityContextHolder: {}",
            SecurityContextHolder.getContext().getAuthentication());
      } else {
        LOGGER.info("Token no válido o nulo");
      }

    } catch (Exception e) {
      LOGGER.error("Error en filtro de autenticación: {}", e.getMessage(), e);
      response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Error interno de autenticación");
      return;
    }

    filterChain.doFilter(request, response);
  }
}