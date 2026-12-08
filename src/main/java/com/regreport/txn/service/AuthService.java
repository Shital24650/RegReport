package com.regreport.txn.service;

import com.regreport.txn.dto.*;
import com.regreport.txn.repository.UserRepository;
import com.regreport.txn.security.JwtService;
import org.springframework.security.authentication.*;
import org.springframework.stereotype.Service;
import java.time.Instant;

@Service
public class AuthService {
    private final AuthenticationManager authenticationManager;
    private final UserRepository users;
    private final JwtService jwtService;

    public AuthService(AuthenticationManager authenticationManager, UserRepository users, JwtService jwtService) {
        this.authenticationManager = authenticationManager;
        this.users = users;
        this.jwtService = jwtService;
    }

    public LoginResponse login(LoginRequest request) {
        authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(request.username(), request.password()));
        var user = users.findByUsername(request.username()).orElseThrow();
        return new LoginResponse(jwtService.generateToken(user), "Bearer",
                Instant.now().plusSeconds(jwtService.getExpirationSeconds()), user.getRole().name());
    }
}
