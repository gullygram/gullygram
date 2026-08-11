package com.gullygram.backend.service;

import com.gullygram.backend.dto.response.AdminUserResponse;
import com.gullygram.backend.entity.User;
import com.gullygram.backend.entity.UserProfile;
import com.gullygram.backend.exception.BadRequestException;
import com.gullygram.backend.repository.UserProfileRepository;
import com.gullygram.backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.UUID;

/** Admin user management: list users, change roles, suspend/activate accounts. */
@Service
@RequiredArgsConstructor
public class AdminService {

    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;

    /**
     * @param managed {@code true} shows only login-less children, {@code false}
     *                only real accounts, null both. The roster fills this list
     *                with credential-less child profiles, so without a way to
     *                separate them the screen gets less usable as the product
     *                succeeds.
     */
    @Transactional(readOnly = true)
    public Page<AdminUserResponse> listUsers(String role, Boolean managed, int page, int size) {
        var pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        boolean byRole = StringUtils.hasText(role);

        Page<User> users;
        if (byRole && managed != null) {
            users = userRepository.findByRoleAndManaged(parseRole(role), managed, pageable);
        } else if (byRole) {
            users = userRepository.findByRole(parseRole(role), pageable);
        } else if (managed != null) {
            users = userRepository.findByManaged(managed, pageable);
        } else {
            users = userRepository.findAll(pageable);
        }
        return users.map(this::toResponse);
    }

    @Transactional
    public AdminUserResponse changeRole(UUID adminId, UUID targetId, String role) {
        if (adminId.equals(targetId)) {
            throw new BadRequestException("Admins cannot change their own role");
        }
        User user = userRepository.findById(targetId)
            .orElseThrow(() -> new BadRequestException("User not found"));
        user.setRole(parseRole(role));
        return toResponse(userRepository.save(user));
    }

    @Transactional
    public AdminUserResponse changeStatus(UUID adminId, UUID targetId, String status) {
        if (adminId.equals(targetId)) {
            throw new BadRequestException("Admins cannot suspend themselves");
        }
        User user = userRepository.findById(targetId)
            .orElseThrow(() -> new BadRequestException("User not found"));
        User.UserStatus parsed;
        try {
            parsed = User.UserStatus.valueOf(status.trim().toUpperCase());
        } catch (Exception e) {
            throw new BadRequestException("Invalid status: " + status);
        }
        if (parsed == User.UserStatus.DELETED) {
            throw new BadRequestException("Use the account deletion flow instead");
        }
        user.setStatus(parsed);
        return toResponse(userRepository.save(user));
    }

    private User.Role parseRole(String role) {
        try {
            return User.Role.valueOf(role.trim().toUpperCase());
        } catch (Exception e) {
            throw new BadRequestException("Invalid role: " + role);
        }
    }

    private AdminUserResponse toResponse(User user) {
        UserProfile profile = userProfileRepository.findById(user.getId()).orElse(null);
        User guardian = user.getManagedBy();
        String guardianName = guardian != null && guardian.getProfile() != null
            ? guardian.getProfile().getRealName() : null;
        return AdminUserResponse.from(user,
            profile != null ? profile.getAlias() : null,
            profile != null ? profile.getRealName() : null,
            guardianName);
    }
}
