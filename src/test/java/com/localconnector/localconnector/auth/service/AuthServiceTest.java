
package com.localconnector.localconnector.auth.service;

import com.localconnector.localconnector.auth.exception.EmailAlreadyRegisteredException;
import com.localconnector.localconnector.user.dto.RegisterRequest;
import com.localconnector.localconnector.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.localconnector.localconnector.user.dto.RegisterResponse;

import com.localconnector.localconnector.user.entity.User;
import java.lang.reflect.Field;
import org.mockito.ArgumentCaptor;

import com.localconnector.localconnector.auth.dto.LoginRequest;
import com.localconnector.localconnector.user.entity.AccountStatus;
import com.localconnector.localconnector.user.repository.UserAuthenticationDetails;
import java.util.Optional;
import java.util.UUID;
import com.localconnector.localconnector.auth.exception.InvalidCredentialsException;

import static org.mockito.Mockito.never;
import static org.mockito.ArgumentMatchers.anyString;


@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private AuthService authService;

    @Test
    void registerShouldRejectDuplicateEmail() {

        RegisterRequest request = new RegisterRequest();
        request.setEmail("existing@example.com");
        request.setPassword("StrongPass123");

        when(userRepository.existsByNormalizedEmail("existing@example.com"))
                .thenReturn(true);

        assertThrows(EmailAlreadyRegisteredException.class, () -> authService.register(request));

        verify(userRepository).existsByNormalizedEmail(
                "existing@example.com");

        verify(userRepository, never()).save(any());
        verify(passwordEncoder, never()).encode(anyString());
    }


    @Test
    void registerShouldSuccessfullyRegisterNewUser() {

        RegisterRequest request = new RegisterRequest();
        request.setEmail("newuser@example.com");
        request.setPassword("StrongPass123");

        when(userRepository.existsByNormalizedEmail(
                "newuser@example.com"))
                .thenReturn(false);

        when(passwordEncoder.encode("StrongPass123"))
                .thenReturn("mocked_bcrypt_hash");

        when(userRepository.save(any()))
                .thenAnswer(invocation -> invocation.getArgument(0));

        RegisterResponse response = authService.register(request);

        assertNotNull(response);
        assertEquals("newuser@example.com", response.getEmail());
        assertEquals("Registration successful", response.getMessage());

        verify(passwordEncoder).encode("StrongPass123");
        verify(userRepository).save(any());
    }


    @Test
    void registerShouldNormalizeEmailBeforeSaving() {

        RegisterRequest request = new RegisterRequest();
        request.setEmail(" User@Example.com ");
        request.setPassword("StrongPass123");

        when(userRepository.existsByNormalizedEmail("user@example.com"))
                .thenReturn(false);

        when(passwordEncoder.encode("StrongPass123"))
                .thenReturn("mocked_bcrypt_hash");

        when(userRepository.save(any()))
                .thenAnswer(invocation -> invocation.getArgument(0));

        authService.register(request);

        verify(userRepository).existsByNormalizedEmail("user@example.com");

        verify(userRepository).save(argThat(user ->
                user.getEmail().equals("User@Example.com")
                        && user.getNormalizedEmail().equals("user@example.com")
        ));
    }



    @Test
    void registerShouldStoreEncodedPassword() throws Exception {

        RegisterRequest request = new RegisterRequest();
        request.setEmail("secureuser@example.com");
        request.setPassword("StrongPass123");

        when(userRepository.existsByNormalizedEmail("secureuser@example.com"))
                .thenReturn(false);

        when(passwordEncoder.encode("StrongPass123"))
                .thenReturn("mocked_bcrypt_hash");

        when(userRepository.save(any(User.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        authService.register(request);

        ArgumentCaptor<User> userCaptor =
                ArgumentCaptor.forClass(User.class);

        verify(userRepository).save(userCaptor.capture());

        Field passwordHashField =
                User.class.getDeclaredField("passwordHash");

        passwordHashField.setAccessible(true);

        String storedPassword =
                (String) passwordHashField.get(userCaptor.getValue());

        assertEquals("mocked_bcrypt_hash", storedPassword);
        assertNotEquals("StrongPass123", storedPassword);
    }




    @Test
    void verifyCredentialsShouldSucceedWithCorrectPassword() {

        UUID userId = UUID.randomUUID();

        LoginRequest request = new LoginRequest();
        request.setEmail("user@example.com");
        request.setPassword("StrongPass123");

        UserAuthenticationDetails user =
                mock(UserAuthenticationDetails.class);

        when(userRepository.findAuthenticationDetailsByNormalizedEmail(
                "user@example.com"))
                .thenReturn(Optional.of(user));

        when(user.getPasswordHash())
                .thenReturn("stored_bcrypt_hash");

        when(user.getAccountStatus())
                .thenReturn(AccountStatus.ACTIVE);

        when(user.getId()).thenReturn(userId);

        when(passwordEncoder.matches(
                "StrongPass123",
                "stored_bcrypt_hash"))
                .thenReturn(true);

        UUID result = authService.verifyCredentials(request);

        assertEquals(userId, result);

        verify(passwordEncoder).matches(
                "StrongPass123",
                "stored_bcrypt_hash");
    }


    @Test
    void verifyCredentialsShouldRejectIncorrectPassword() {
        LoginRequest request = new LoginRequest();
        request.setEmail("user@example.com");
        request.setPassword("WrongPass123");

        UserAuthenticationDetails user = mock(UserAuthenticationDetails.class);

        when(userRepository.findAuthenticationDetailsByNormalizedEmail("user@example.com"))
                .thenReturn(Optional.of(user));
        when(user.getPasswordHash()).thenReturn("stored_bcrypt_hash");
        when(passwordEncoder.matches("WrongPass123", "stored_bcrypt_hash"))
                .thenReturn(false);

        assertThrows(
                InvalidCredentialsException.class,
                () -> authService.verifyCredentials(request)
        );
    }

    @Test
    void verifyCredentialsShouldRejectUnknownEmail() {
        LoginRequest request = new LoginRequest();
        request.setEmail("unknown@example.com");
        request.setPassword("StrongPass123");

        when(userRepository.findAuthenticationDetailsByNormalizedEmail("unknown@example.com"))
                .thenReturn(Optional.empty());

        assertThrows(
                InvalidCredentialsException.class,
                () -> authService.verifyCredentials(request)
        );

        verify(passwordEncoder, never()).matches(anyString(), anyString());
    }
}
