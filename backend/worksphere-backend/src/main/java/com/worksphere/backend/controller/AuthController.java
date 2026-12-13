package com.worksphere.backend.controller;

import com.worksphere.backend.security.JwtUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import com.worksphere.backend.security.WorkSpherePrincipal;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final JwtUtils jwtUtils;

    @PostMapping("/login")
    public AuthResponse login(@RequestBody AuthRequest request) {
        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.username(), request.password())
            );
        } catch (AuthenticationException e) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials", e);
        }

        WorkSpherePrincipal userDetails = (WorkSpherePrincipal) authentication.getPrincipal();
        String token = jwtUtils.generateToken(userDetails);
        
        return new AuthResponse(token, userDetails.getModules(), userDetails.isPasswordChangeRequired());
    }
}

record AuthRequest(String username, String password) {}
record AuthResponse(String token, List<String> modules, boolean passwordChangeRequired) {}
