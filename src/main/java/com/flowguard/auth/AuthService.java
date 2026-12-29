package com.flowguard.auth;

import com.flowguard.auth.dto.LoginRequest;
import com.flowguard.auth.dto.LoginResponse;
import com.flowguard.auth.dto.RegisterRequest;
import com.flowguard.auth.dto.UserResponse;
import com.flowguard.common.BadRequestException;
import com.flowguard.common.ConflictException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Optional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private static final int BCRYPT_MAX_BYTES = 72;

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;
    private final String dummyHash;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, TokenService tokenService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
        this.dummyHash = passwordEncoder.encode("no-user-has-this-password");
    }

    public UserResponse register(RegisterRequest request) {
        // BCrypt reads at most 72 bytes, and characters such as emoji take more than one byte each.
        if (request.password().getBytes(StandardCharsets.UTF_8).length > BCRYPT_MAX_BYTES) {
            throw new BadRequestException("Password must be at most 72 bytes long");
        }

        String email = normalise(request.email());
        if (userRepository.existsByEmail(email)) {
            throw emailAlreadyUsed();
        }

        User user = new User(email, passwordEncoder.encode(request.password()), Role.USER);
        try {
            return UserResponse.from(userRepository.saveAndFlush(user));
        } catch (DataIntegrityViolationException e) {
            // Two requests can pass the check above at the same time. The database lets only one in.
            throw emailAlreadyUsed();
        }
    }

    public LoginResponse login(LoginRequest request) {
        Optional<User> user = userRepository.findByEmail(normalise(request.email()));

        // For an unknown email we still compare against a dummy hash. Otherwise the faster reply
        // would tell an attacker which emails are registered.
        String hash = user.map(User::getPasswordHash).orElse(dummyHash);
        boolean passwordMatches = passwordEncoder.matches(request.password(), hash);

        if (user.isEmpty() || !passwordMatches) {
            throw new BadCredentialsException("Invalid email or password");
        }
        return tokenService.createToken(user.get());
    }

    private static ConflictException emailAlreadyUsed() {
        return new ConflictException("This email is already registered");
    }

    private static String normalise(String email) {
        return email.toLowerCase(Locale.ROOT);
    }
}
