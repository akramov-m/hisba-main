package main.example.hisba_main.user.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import main.example.hisba_main.auth.service.TokenService;
import main.example.hisba_main.common.exception.BadRequestException;
import main.example.hisba_main.common.exception.ConflictException;
import main.example.hisba_main.common.exception.NotFoundException;
import main.example.hisba_main.common.util.Passwords;
import main.example.hisba_main.user.dto.EmployeeCreateRequest;
import main.example.hisba_main.user.dto.EmployeeUpdateRequest;
import main.example.hisba_main.user.dto.UserDetailsResponse;
import main.example.hisba_main.user.dto.UserPageResponse;
import main.example.hisba_main.user.entity.Role;
import main.example.hisba_main.user.service.EmployeeService;
import main.example.hisba_main.user.service.UserService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class EmployeeServiceImpl implements EmployeeService {

    static final int MAX_PAGE_SIZE = 100;

    private final UserService userService;
    private final TokenService tokenService;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public UserDetailsResponse create(EmployeeCreateRequest request) {
        checkPassword(request.password());
        if (userService.existsByEmail(request.email())) {
            throw new ConflictException("Email is already registered: " + request.email().trim());
        }
        UUID id = userService.create(request.email(), request.fullName(), passwordEncoder.encode(request.password()),
                Role.EMPLOYEE);
        return getById(id);
    }

    @Override
    public UserPageResponse findAll(String query, Boolean enabled, int page, int size) {
        if (page < 0) {
            throw new BadRequestException("page must not be negative");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new BadRequestException("size must be between 1 and " + MAX_PAGE_SIZE);
        }
        return userService.search(Role.EMPLOYEE, query, enabled, page, size);
    }

    @Override
    public UserDetailsResponse getById(UUID employeeId) {
        return userService.findDetailsById(employeeId)
                .filter(user -> user.role() == Role.EMPLOYEE)
                .orElseThrow(() -> new NotFoundException("Employee not found: " + employeeId));
    }

    @Override
    @Transactional
    public UserDetailsResponse update(UUID employeeId, EmployeeUpdateRequest request) {
        getById(employeeId);
        boolean passwordChanged = request.password() != null;
        if (passwordChanged) {
            checkPassword(request.password());
            userService.updatePasswordHash(employeeId, passwordEncoder.encode(request.password()));
        }
        UserDetailsResponse updated = userService.update(employeeId, request.email(), request.fullName(),
                request.enabled());
        if (passwordChanged || !updated.enabled()) {
            tokenService.revokeAllForUser(employeeId);
        }
        return updated;
    }

    @Override
    @Transactional
    public void deactivate(UUID employeeId) {
        UserDetailsResponse employee = getById(employeeId);
        if (employee.enabled()) {
            userService.update(employeeId, employee.email(), employee.fullName(), false);
        }
        tokenService.revokeAllForUser(employeeId);
        log.info("Employee deactivated: id={}", employeeId);
    }

    private static void checkPassword(String password) {
        if (!Passwords.fitsBcrypt(password)) {
            throw new BadRequestException("password: must be at most " + Passwords.MAX_BYTES + " bytes");
        }
    }
}
