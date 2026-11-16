
package com.localconnector.localconnector.user.service;

import com.localconnector.localconnector.user.entity.User;
import com.localconnector.localconnector.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class UserService {

    private final UserRepository userRepository;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public Optional<User> findById(UUID userId) {
        return userRepository.findById(userId);
    }

    public boolean emailExists(String normalizedEmail) {
        return userRepository.existsByNormalizedEmail(normalizedEmail);
    }
}
