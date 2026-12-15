package com.urlshortener.link.service;

import com.urlshortener.link.dto.LoginRequest;
import com.urlshortener.link.dto.RegisterRequest;
import com.urlshortener.link.dto.TokenResponse;
import com.urlshortener.link.dto.UserResponse;
import com.urlshortener.link.exception.EmailAlreadyExistsException;
import com.urlshortener.link.exception.InvalidCredentialsException;
import com.urlshortener.link.model.User;
import com.urlshortener.link.repository.UserRepository;
import java.time.Instant;
import java.util.Locale;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private static final String TOKEN_TYPE = "Bearer";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    // Creates an account. The password is stored as a BCrypt hash.
    public UserResponse register(RegisterRequest request) {
        String email = normalize(request.email());
        checkEmailIsNotTaken(email);

        User user = new User(null, email, passwordEncoder.encode(request.password()), Instant.now());
        User saved = save(user);

        return new UserResponse(saved.getId(), saved.getEmail());
    }

    // Checks the password and returns a token
    public TokenResponse login(LoginRequest request) {
        User user = userRepository.findByEmail(normalize(request.email()))
                .orElseThrow(() -> new InvalidCredentialsException("Invalid email or password"));
        checkPassword(request.password(), user);

        return new TokenResponse(jwtService.createToken(user), TOKEN_TYPE, jwtService.ttlInSeconds());
    }

    private void checkEmailIsNotTaken(String email) {
        if (userRepository.existsByEmail(email)) {
            throw new EmailAlreadyExistsException("Email is already registered");
        }
    }

    // Two people registering the same email at the same moment: the database unique rule stops the second
    private User save(User user) {
        try {
            return userRepository.save(user);
        } catch (DataIntegrityViolationException e) {
            throw new EmailAlreadyExistsException("Email is already registered");
        }
    }

    // Same message for a wrong email and a wrong password, so nobody can find out which emails exist
    private void checkPassword(String password, User user) {
        if (!passwordEncoder.matches(password, user.getPasswordHash())) {
            throw new InvalidCredentialsException("Invalid email or password");
        }
    }

    private String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
