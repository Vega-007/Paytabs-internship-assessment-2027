package com.paytabs.router.controller;

import com.paytabs.router.client.CardProcessorClient;
import com.paytabs.router.dto.LoginRequest;
import com.paytabs.router.dto.LoginResponse;
import com.paytabs.router.dto.ProcessorCardSummary;
import com.paytabs.router.dto.UserProfileDto;
import com.paytabs.router.model.Role;
import com.paytabs.router.security.AuthenticatedUser;
import com.paytabs.router.security.CardMaskingUtil;
import com.paytabs.router.security.JwtService;
import com.paytabs.router.security.TokenRevocationService;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final TokenRevocationService tokenRevocationService;
    private final CardProcessorClient cardProcessorClient;

    public AuthController(
            AuthenticationManager authenticationManager,
            JwtService jwtService,
            TokenRevocationService tokenRevocationService,
            CardProcessorClient cardProcessorClient
    ) {
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.tokenRevocationService = tokenRevocationService;
        this.cardProcessorClient = cardProcessorClient;
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        Authentication auth = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.username().trim(), request.password())
        );

        AuthenticatedUser user = (AuthenticatedUser) auth.getPrincipal();
        String token = jwtService.generateToken(user);
        UserProfileDto profile = buildProfile(user);

        return ResponseEntity.ok(new LoginResponse(
                token,
                "Bearer",
                jwtService.getExpirationSeconds(),
                profile
        ));
    }

    @PostMapping("/logout")
    public ResponseEntity<Map<String, String>> logout(HttpServletRequest request) {
        String authHeader = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            String token = authHeader.substring(7).trim();
            try {
                Claims claims = jwtService.parseAndValidate(token);
                tokenRevocationService.revoke(claims.getId(), claims.getExpiration().toInstant());
            } catch (JwtException ignored) {
                // Token already invalid or expired
            }
        }
        return ResponseEntity.ok(Map.of(
                "status", "SUCCESS",
                "message", "Logged out successfully"
        ));
    }

    @GetMapping("/me")
    public ResponseEntity<UserProfileDto> me(@AuthenticationPrincipal AuthenticatedUser user) {
        return ResponseEntity.ok(buildProfile(user));
    }

    private UserProfileDto buildProfile(AuthenticatedUser user) {
        String maskedCard = null;
        String cardStatus = null;
        if (user.getRole() == Role.CUSTOMER && user.getCardNumber() != null) {
            maskedCard = CardMaskingUtil.mask(user.getCardNumber());
            try {
                cardStatus = cardProcessorClient.getCardSummary(user.getCardNumber())
                        .map(ProcessorCardSummary::status)
                        .orElse("UNKNOWN");
            } catch (RuntimeException ignored) {
                cardStatus = "UNAVAILABLE";
            }
        }
        return new UserProfileDto(
                user.getUsername(),
                user.getFullName(),
                user.getRole(),
                maskedCard,
                cardStatus
        );
    }
}
