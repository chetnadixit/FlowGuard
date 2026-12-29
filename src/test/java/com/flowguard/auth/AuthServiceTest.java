package com.flowguard.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.flowguard.auth.dto.LoginRequest;
import com.flowguard.auth.dto.LoginResponse;
import com.flowguard.auth.dto.RegisterRequest;
import com.flowguard.common.BadRequestException;
import com.flowguard.common.ConflictException;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    // The real encoder with its lowest cost, so that the tests check real hashes and stay fast.
    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);

    @Mock
    private UserRepository userRepository;

    @Mock
    private TokenService tokenService;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(userRepository, passwordEncoder, tokenService);
    }

    @Test
    void registerSavesALowercaseEmailAHashedPasswordAndTheUserRole() {
        when(userRepository.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));

        authService.register(new RegisterRequest("Asha@Example.com", "secret-password"));

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).saveAndFlush(saved.capture());
        User user = saved.getValue();
        assertThat(user.getEmail()).isEqualTo("asha@example.com");
        assertThat(user.getRole()).isEqualTo(Role.USER);
        assertThat(user.getPasswordHash()).isNotEqualTo("secret-password");
        assertThat(passwordEncoder.matches("secret-password", user.getPasswordHash())).isTrue();
    }

    @Test
    void registerRejectsAnEmailThatIsAlreadyUsed() {
        when(userRepository.existsByEmail("asha@example.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(new RegisterRequest("asha@example.com", "secret-password")))
                .isInstanceOf(ConflictException.class);
        verify(userRepository, never()).saveAndFlush(any());
    }

    @Test
    void registerReportsAUsedEmailWhenAnotherRequestSavesItFirst() {
        when(userRepository.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("duplicate"));

        assertThatThrownBy(() -> authService.register(new RegisterRequest("asha@example.com", "secret-password")))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void registerRejectsAPasswordThatIsTooLongForBCrypt() {
        // 40 characters, but 80 bytes.
        String password = "é".repeat(40);

        assertThatThrownBy(() -> authService.register(new RegisterRequest("asha@example.com", password)))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void loginReturnsATokenWhenThePasswordIsCorrect() {
        User user = new User("asha@example.com", passwordEncoder.encode("secret-password"), Role.USER);
        LoginResponse expected = new LoginResponse("token", "Bearer", Instant.now());
        when(userRepository.findByEmail("asha@example.com")).thenReturn(Optional.of(user));
        when(tokenService.createToken(user)).thenReturn(expected);

        assertThat(authService.login(new LoginRequest("Asha@Example.com", "secret-password"))).isEqualTo(expected);
    }

    @Test
    void loginRejectsAWrongPassword() {
        User user = new User("asha@example.com", passwordEncoder.encode("secret-password"), Role.USER);
        when(userRepository.findByEmail("asha@example.com")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> authService.login(new LoginRequest("asha@example.com", "wrong-password")))
                .isInstanceOf(BadCredentialsException.class);
        verify(tokenService, never()).createToken(any());
    }

    @Test
    void loginRejectsAnUnknownEmail() {
        when(userRepository.findByEmail("nobody@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login(new LoginRequest("nobody@example.com", "secret-password")))
                .isInstanceOf(BadCredentialsException.class);
    }
}
