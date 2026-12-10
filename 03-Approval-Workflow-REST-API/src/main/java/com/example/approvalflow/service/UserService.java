package com.example.approvalflow.service;

import com.example.approvalflow.dto.UserResponseDto;
import com.example.approvalflow.enums.RequestStatus;
import com.example.approvalflow.exception.BadRequestException;
import com.example.approvalflow.exception.ResourceNotFoundException;
import com.example.approvalflow.model.User;
import com.example.approvalflow.repository.RequestRepository;
import com.example.approvalflow.repository.UserRepository;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

@Service
public class UserService {

    /** Requests that are still waiting for a reviewer's decision count as "active". */
    static final Set<RequestStatus> ACTIVE_REQUEST_STATUSES =
            EnumSet.of(RequestStatus.PENDING, RequestStatus.ESCALATED);

    private final UserRepository userRepository;
    private final RequestRepository requestRepository;

    public UserService(UserRepository userRepository, RequestRepository requestRepository) {
        this.userRepository = userRepository;
        this.requestRepository = requestRepository;
    }

    public List<User> findAll() {
        return userRepository.findAll();
    }

    public User findById(String id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + id));
    }

    /** Finds a user and rejects inactive accounts, for operations that need an active user. */
    public User findActiveUser(String id, String label) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(label + " not found: " + id));
        if (!user.isActive()) {
            throw new BadRequestException(label + " is inactive");
        }
        return user;
    }

    public User setActive(String id, boolean active) {
        User user = findById(id);
        user.setActive(active);
        user.setUpdatedAt(Instant.now());
        user.setVersion(user.getVersion() + 1);
        return userRepository.save(user);
    }

    /**
     * Recomputes users.activeRequestCount from the requests collection instead of
     * incrementing/decrementing it, so the counter cannot drift if one of the two
     * document writes fails (no multi-document transaction needed).
     */
    public void refreshActiveRequestCount(String userId) {
        userRepository.findById(userId).ifPresent(user -> {
            int count = (int) requestRepository
                    .countByCreatedByUserIdAndStatusInAndDeletedFalse(userId, ACTIVE_REQUEST_STATUSES);
            if (user.getActiveRequestCount() != count) {
                user.setActiveRequestCount(count);
                user.setUpdatedAt(Instant.now());
                user.setVersion(user.getVersion() + 1);
                userRepository.save(user);
            }
        });
    }

    /** Maps a User to its safe DTO: passwordHash is never included. */
    public static UserResponseDto toDto(User user) {
        return new UserResponseDto(
                user.getId(), user.getName(), user.getEmail(), user.getRole(),
                user.isActive(), user.getActiveRequestCount());
    }
}
