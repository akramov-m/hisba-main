package main.example.hisba_main.user.service;

import main.example.hisba_main.user.dto.EmployeeCreateRequest;
import main.example.hisba_main.user.dto.EmployeeUpdateRequest;
import main.example.hisba_main.user.dto.UserDetailsResponse;
import main.example.hisba_main.user.dto.UserPageResponse;

import java.util.UUID;

public interface EmployeeService {

    UserDetailsResponse create(EmployeeCreateRequest request);

    UserPageResponse findAll(String query, Boolean enabled, int page, int size);

    UserDetailsResponse getById(UUID employeeId);

    UserDetailsResponse update(UUID employeeId, EmployeeUpdateRequest request);

    void deactivate(UUID employeeId);
}
