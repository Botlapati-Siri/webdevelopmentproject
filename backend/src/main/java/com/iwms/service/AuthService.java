package com.iwms.service;

import com.iwms.config.JwtUtils;
import com.iwms.dto.JwtResponse;
import com.iwms.dto.LoginRequest;
import com.iwms.dto.UserRegistrationRequest;
import com.iwms.entity.Role;
import com.iwms.entity.User;
import com.iwms.entity.Warehouse;
import com.iwms.repository.UserRepository;
import com.iwms.repository.WarehouseRepository;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final JwtUtils jwtUtils;
    private final UserRepository userRepository;
    private final WarehouseRepository warehouseRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditLogService auditLogService;

    public AuthService(AuthenticationManager authenticationManager, JwtUtils jwtUtils,
                       UserRepository userRepository, WarehouseRepository warehouseRepository,
                       PasswordEncoder passwordEncoder, AuditLogService auditLogService) {
        this.authenticationManager = authenticationManager;
        this.jwtUtils = jwtUtils;
        this.userRepository = userRepository;
        this.warehouseRepository = warehouseRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditLogService = auditLogService;
    }

    public JwtResponse authenticateUser(LoginRequest loginRequest) {
        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(
                            loginRequest.getUsername().trim(),
                            loginRequest.getPassword()));
        } catch (BadCredentialsException exception) {
            throw new RuntimeException("Invalid username or password");
        } catch (DisabledException exception) {
            throw new RuntimeException("This account is inactive");
        }

        SecurityContextHolder.getContext().setAuthentication(authentication);
        String jwt = jwtUtils.generateJwtToken(authentication);

        User userDetails = (User) authentication.getPrincipal();
        
        Long warehouseId = null;
        String warehouseName = null;
        if (userDetails.getWarehouse() != null) {
            warehouseId = userDetails.getWarehouse().getId();
            warehouseName = userDetails.getWarehouse().getName();
        }

        auditLogService.log("USER_LOGIN", "User logged in successfully: " + userDetails.getUsername());

        return JwtResponse.builder()
                .token(jwt)
                .id(userDetails.getId())
                .username(userDetails.getUsername())
                .email(userDetails.getEmail())
                .role(userDetails.getRole().name())
                .warehouseId(warehouseId)
                .warehouseName(warehouseName)
                .build();
    }

    @Transactional
    public User registerUser(UserRegistrationRequest registrationRequest) {
        if (userRepository.existsByUsername(registrationRequest.getUsername())) {
            throw new RuntimeException("Error: Username is already taken!");
        }

        if (userRepository.existsByEmail(registrationRequest.getEmail())) {
            throw new RuntimeException("Error: Email is already in use!");
        }

        Warehouse warehouse = null;
        if (registrationRequest.getWarehouseId() != null) {
            warehouse = warehouseRepository.findById(registrationRequest.getWarehouseId())
                    .orElseThrow(() -> new RuntimeException("Error: Warehouse not found."));
        }

        final Role role;
        try {
            role = Role.valueOf(registrationRequest.getRole().trim().toUpperCase());
        } catch (IllegalArgumentException | NullPointerException exception) {
            throw new RuntimeException("Invalid role. Allowed roles: ADMIN, WAREHOUSE_MANAGER, WAREHOUSE_STAFF, SALES_TEAM");
        }

        User user = User.builder()
                .username(registrationRequest.getUsername())
                .email(registrationRequest.getEmail())
                .password(passwordEncoder.encode(registrationRequest.getPassword()))
                .role(role)
                .warehouse(warehouse)
                .build();

        User savedUser = userRepository.save(user);
        auditLogService.log("USER_REGISTRATION", "Admin registered user: " + user.getUsername() + " with role: " + user.getRole());
        return savedUser;
    }

    public List<User> getAllUsers() {
        return userRepository.findAll();
    }

    @Transactional
    public User updateUser(Long id, com.iwms.dto.UserRegistrationRequest request) {
        User user = userRepository.findById(id).orElseThrow(() -> new RuntimeException("User not found"));
        if (request.getEmail() != null) user.setEmail(request.getEmail());
        if (request.getRole() != null) user.setRole(Role.valueOf(request.getRole()));
        if (request.getPassword() != null && !request.getPassword().isBlank()) {
            user.setPassword(passwordEncoder.encode(request.getPassword()));
        }
        if (request.getWarehouseId() != null) {
            user.setWarehouse(warehouseRepository.findById(request.getWarehouseId())
                    .orElseThrow(() -> new RuntimeException("Warehouse not found")));
        }
        User saved = userRepository.save(user);
        auditLogService.log("USER_UPDATE", "Updated user account: " + saved.getUsername());
        return saved;
    }

    @Transactional
    public void deactivateUser(Long id) {
        User user = userRepository.findById(id).orElseThrow(() -> new RuntimeException("User not found"));
        user.setActive(false);
        userRepository.save(user);
        auditLogService.log("USER_DEACTIVATE", "Deactivated user account: " + user.getUsername());
    }

    public User getProfile() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof User user)) {
            throw new RuntimeException("No authenticated user");
        }
        return user;
    }
}
