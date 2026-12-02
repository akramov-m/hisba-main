package main.example.hisba_main.user.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import main.example.hisba_main.common.config.OpenApiConfig;
import main.example.hisba_main.user.dto.EmployeeCreateRequest;
import main.example.hisba_main.user.dto.EmployeeUpdateRequest;
import main.example.hisba_main.user.dto.UserDetailsResponse;
import main.example.hisba_main.user.dto.UserPageResponse;
import main.example.hisba_main.user.service.EmployeeService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@Tag(name = "Employees", description = "Competition Committee employees; managed by the super admin only")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
@RestController
@RequestMapping("/api/employees")
@RequiredArgsConstructor
public class EmployeeController {

    private final EmployeeService employeeService;

    @Operation(summary = "Create an employee account")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UserDetailsResponse create(@Valid @RequestBody EmployeeCreateRequest request) {
        return employeeService.create(request);
    }

    @Operation(summary = "Employees, newest first; q searches e-mail and name")
    @GetMapping
    public UserPageResponse findAll(@RequestParam(required = false) String q,
                                    @RequestParam(required = false) Boolean enabled,
                                    @RequestParam(defaultValue = "0") int page,
                                    @RequestParam(defaultValue = "20") int size) {
        return employeeService.findAll(q, enabled, page, size);
    }

    @Operation(summary = "One employee")
    @GetMapping("/{id}")
    public UserDetailsResponse getById(@PathVariable UUID id) {
        return employeeService.getById(id);
    }

    @Operation(summary = "Update e-mail, name, active flag and optionally the password")
    @PutMapping("/{id}")
    public UserDetailsResponse update(@PathVariable UUID id, @Valid @RequestBody EmployeeUpdateRequest request) {
        return employeeService.update(id, request);
    }

    @Operation(summary = "Deactivate the employee and end all sessions (the account is kept for history)")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deactivate(@PathVariable UUID id) {
        employeeService.deactivate(id);
    }
}
