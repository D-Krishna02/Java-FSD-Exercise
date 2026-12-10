package com.training.employee_management.controller;

import com.training.employee_management.common.ApiResponse;
import com.training.employee_management.dto.EmployeeRequest;
import com.training.employee_management.dto.EmployeeResponse;
import com.training.employee_management.service.EmployeeService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/employees")
public class EmployeeController {

    private final EmployeeService employeeService;

    public EmployeeController(EmployeeService employeeService) {
        this.employeeService = employeeService;
    }

    @Operation(summary = "Create a new employee")
    @PostMapping
    public ResponseEntity<ApiResponse<EmployeeResponse>> create(@Valid @RequestBody EmployeeRequest request) {
        EmployeeResponse created = employeeService.createEmployee(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Employee created successfully", created));
    }

    @Operation(summary = "Get all employees")
    @GetMapping
    public ResponseEntity<ApiResponse<List<EmployeeResponse>>> getAll() {
        return ResponseEntity.ok(
                ApiResponse.success("Employees fetched successfully", employeeService.getAllEmployees()));
    }

    @Operation(summary = "Get an employee by employeeId")
    @GetMapping("/{employeeId}")
    public ResponseEntity<ApiResponse<EmployeeResponse>> getById(@PathVariable String employeeId) {
        return ResponseEntity.ok(
                ApiResponse.success("Employee fetched successfully", employeeService.getEmployeeById(employeeId)));
    }

    @Operation(summary = "Update employee details and status")
    @PutMapping("/{employeeId}")
    public ResponseEntity<ApiResponse<EmployeeResponse>> update(
            @PathVariable String employeeId,
            @Valid @RequestBody EmployeeRequest request) {
        return ResponseEntity.ok(
                ApiResponse.success("Employee updated successfully", employeeService.updateEmployee(employeeId, request)));
    }

    @Operation(summary = "Delete an employee")
    @DeleteMapping("/{employeeId}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable String employeeId) {
        employeeService.deleteEmployee(employeeId);
        return ResponseEntity.ok(ApiResponse.success("Employee deleted successfully", null));
    }

    @Operation(summary = "Get employees by department")
    @GetMapping("/department/{department}")
    public ResponseEntity<ApiResponse<List<EmployeeResponse>>> byDepartment(@PathVariable String department) {
        return ResponseEntity.ok(
                ApiResponse.success("Employees fetched by department", employeeService.getByDepartment(department)));
    }

    @Operation(summary = "Get employees by employment type")
    @GetMapping("/type/{type}")
    public ResponseEntity<ApiResponse<List<EmployeeResponse>>> byType(@PathVariable String type) {
        return ResponseEntity.ok(
                ApiResponse.success("Employees fetched by employment type", employeeService.getByType(type)));
    }
}