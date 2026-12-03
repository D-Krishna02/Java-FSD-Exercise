package com.training.employee_management.controller;

import com.training.employee_management.dto.EmployeeRequest;
import com.training.employee_management.dto.EmployeeResponse;
import com.training.employee_management.service.EmployeeService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/employees")
public class EmployeeController {
    private final EmployeeService service;
    public EmployeeController(EmployeeService service) { this.service = service; }
    @PostMapping
    public ResponseEntity<EmployeeResponse> create(@Valid @RequestBody EmployeeRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createEmployee(request));
    }
    @GetMapping
    public ResponseEntity<List<EmployeeResponse>> getAll() { return ResponseEntity.ok(service.getAllEmployees()); }
    @GetMapping("/{id}")
    public ResponseEntity<EmployeeResponse> getById(@PathVariable Integer id) { return ResponseEntity.ok(service.getEmployeeById(id)); }
    @PutMapping("/{id}")
    public ResponseEntity<EmployeeResponse> update(@PathVariable Integer id, @Valid @RequestBody EmployeeRequest request) {
        return ResponseEntity.ok(service.updateEmployee(id, request));
    }
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Integer id) { service.deleteEmployee(id); return ResponseEntity.noContent().build(); }
    @GetMapping("/department/{department}")
    public ResponseEntity<List<EmployeeResponse>> byDepartment(@PathVariable String department) { return ResponseEntity.ok(service.getByDepartment(department)); }
    @GetMapping("/type/{type}")
    public ResponseEntity<List<EmployeeResponse>> byType(@PathVariable String type) { return ResponseEntity.ok(service.getByType(type)); }
}