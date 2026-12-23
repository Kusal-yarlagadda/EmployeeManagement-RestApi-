package com.spring.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.spring.dto.AuthRequestDTO;
import com.spring.dto.AuthResponseDTO;
import com.spring.security.JwtService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
@Tag(name = "Authentication", description = "JWT authentication endpoints")
public class AuthController {

	private final AuthenticationManager authenticationManager;
	private final JwtService jwtService;

	@PostMapping("/login")
	@Operation(summary = "Authenticate user and issue JWT token", description = "Demo accounts: user/user123 (ROLE_USER) and admin/admin123 (ROLE_ADMIN)")
	public ResponseEntity<AuthResponseDTO> login(@Valid @RequestBody AuthRequestDTO request) {
		Authentication authentication = authenticationManager.authenticate(
				new UsernamePasswordAuthenticationToken(request.getUsername(), request.getPassword()));

		UserDetails userDetails = (UserDetails) authentication.getPrincipal();
		String token = jwtService.generateToken(userDetails);
		List<String> roles = userDetails.getAuthorities().stream()
				.map(GrantedAuthority::getAuthority)
				.toList();

		log.info("Issued JWT token for username={} roles={}", userDetails.getUsername(), roles);

		AuthResponseDTO response = AuthResponseDTO.builder()
				.token(token)
				.tokenType("Bearer")
				.expiresInMs(jwtService.getExpirationMs())
				.username(userDetails.getUsername())
				.roles(roles)
				.build();

		return ResponseEntity.ok(response);
	}
}
