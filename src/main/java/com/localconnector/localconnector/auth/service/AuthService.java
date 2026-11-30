
package com.localconnector.localconnector.auth.service;

import com.localconnector.localconnector.user.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.localconnector.localconnector.user.dto.RegisterRequest;
import com.localconnector.localconnector.user.dto.RegisterResponse;
import java.util.Locale;
import com.localconnector.localconnector.user.entity.User;
import com.localconnector.localconnector.auth.exception.EmailAlreadyRegisteredException;

import com.localconnector.localconnector.auth.dto.LoginRequest;
import com.localconnector.localconnector.auth.exception.InvalidCredentialsException;
import com.localconnector.localconnector.user.entity.AccountStatus;
import com.localconnector.localconnector.user.repository.UserAuthenticationDetails;
import java.util.UUID;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder) {

        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private void checkEmailAvailability(String normalizedEmail) {
        if (userRepository.existsByNormalizedEmail(normalizedEmail)) {
            throw new EmailAlreadyRegisteredException(
                    "An account with this email already exists"
            );
        }
    }

    private String encodePassword(String rawPassword) {
        return passwordEncoder.encode(rawPassword);
    }

    private User createAndSaveUser(String email, String normalizedEmail,
                                   String encodedPassword) {

        User user = User.register(
                email,
                normalizedEmail,
                encodedPassword
        );

        return userRepository.save(user);
    }


    @Transactional
    public RegisterResponse register(RegisterRequest request) {

        String email = request.getEmail().trim();
        String normalizedEmail = normalizeEmail(email);

        checkEmailAvailability(normalizedEmail);

        String encodedPassword = encodePassword(request.getPassword());

        User savedUser = createAndSaveUser(
                email,
                normalizedEmail,
                encodedPassword
        );

        return new RegisterResponse(
                savedUser.getId(),
                savedUser.getEmail(),
                "Registration successful"
        );
    }



    @Transactional(readOnly = true)
    public UUID verifyCredentials(LoginRequest request) {

        String normalizedEmail = normalizeEmail(request.getEmail());

        UserAuthenticationDetails user = userRepository
                .findAuthenticationDetailsByNormalizedEmail(normalizedEmail)
                .orElseThrow(() -> new InvalidCredentialsException(
                        "Invalid email or password"
                ));

        boolean passwordMatches = passwordEncoder.matches(
                request.getPassword(),
                user.getPasswordHash()
        );

        if (!passwordMatches || user.getAccountStatus() != AccountStatus.ACTIVE) {
            throw new InvalidCredentialsException(
                    "Invalid email or password"
            );
        }

        return user.getId();
    }

}
