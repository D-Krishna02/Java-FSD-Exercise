package com.training.employee_management.service;

import com.training.employee_management.common.exception.DuplicateEmployeeException;
import com.training.employee_management.common.exception.ResourceNotFoundException;
import com.training.employee_management.dto.EmployeeRequest;
import com.training.employee_management.dto.EmployeeResponse;
import com.training.employee_management.model.Employee;
import com.training.employee_management.model.Status;
import com.training.employee_management.repository.EmployeeRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.Period;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class EmployeeService {

    private final EmployeeRepository employeeRepository;

    private static final Set<String> DEPARTMENTS =
            Set.of("IT", "HR", "FINANCE", "MARKETING", "SALES", "OPERATIONS");
    private static final Set<String> GENDERS =
            Set.of("MALE", "FEMALE", "OTHER");
    private static final Set<String> TYPES =
            Set.of("FULL_TIME", "PART_TIME", "CONTRACT");

    public EmployeeService(EmployeeRepository employeeRepository) {
        this.employeeRepository = employeeRepository;
    }

    public EmployeeResponse createEmployee(EmployeeRequest r) {
        validateBusinessRules(r);
        checkDuplicates(r, null);

        Employee employee = new Employee(
                r.getFirstName().trim(),
                r.getLastName().trim(),
                normalize(r.getEmail()),
                r.getMobileNumber(),
                r.getDateOfBirth(),
                upper(r.getGender()),
                upper(r.getDepartment()),
                r.getDesignation().trim(),
                r.getSalary(),
                r.getJoiningDate(),
                upper(r.getEmploymentType()),
                r.getExperience(),
                List.copyOf(r.getSkills()),
                r.getPinCode(),
                r.getAddress().trim(),
                Status.ACTIVE
        );

        return toResponse(employeeRepository.save(employee));
    }

    public List<EmployeeResponse> getAllEmployees() {
        return employeeRepository.findAll().stream()
                .map(this::toResponse)
                .toList();
    }

    public EmployeeResponse getEmployeeById(String employeeId) {
        return toResponse(findEmployee(employeeId));
    }

    public EmployeeResponse updateEmployee(String employeeId, EmployeeRequest r) {
        Employee employee = findEmployee(employeeId);
        validateBusinessRules(r);
        checkDuplicates(r, employeeId);

        employee.setFirstName(r.getFirstName().trim());
        employee.setLastName(r.getLastName().trim());
        employee.setEmail(normalize(r.getEmail()));
        employee.setMobileNumber(r.getMobileNumber());
        employee.setDateOfBirth(r.getDateOfBirth());
        employee.setGender(upper(r.getGender()));
        employee.setDepartment(upper(r.getDepartment()));
        employee.setDesignation(r.getDesignation().trim());
        employee.setSalary(r.getSalary());
        employee.setJoiningDate(r.getJoiningDate());
        employee.setEmploymentType(upper(r.getEmploymentType()));
        employee.setExperience(r.getExperience());
        employee.setSkills(List.copyOf(r.getSkills()));
        employee.setPinCode(r.getPinCode());
        employee.setAddress(r.getAddress().trim());
        if (r.getStatus() != null) {
            employee.setStatus(r.getStatus());
        }

        return toResponse(employeeRepository.save(employee));
    }

    public void deleteEmployee(String employeeId) {
        Employee employee = findEmployee(employeeId);
        employeeRepository.delete(employee);
    }

    public List<EmployeeResponse> getByDepartment(String department) {
        String d = upper(department);
        if (!DEPARTMENTS.contains(d)) {
            throw new IllegalArgumentException("Invalid department. Allowed: " + DEPARTMENTS);
        }
        return employeeRepository.findByDepartment(d).stream()
                .map(this::toResponse)
                .toList();
    }

    public List<EmployeeResponse> getByType(String type) {
        String t = upper(type);
        if (!TYPES.contains(t)) {
            throw new IllegalArgumentException("Employment type must be FULL_TIME, PART_TIME or CONTRACT");
        }
        return employeeRepository.findByEmploymentType(t).stream()
                .map(this::toResponse)
                .toList();
    }

    private Employee findEmployee(String employeeId) {
        return employeeRepository.findById(employeeId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found with ID: " + employeeId));
    }

    private void validateBusinessRules(EmployeeRequest r) {
        if (!GENDERS.contains(upper(r.getGender()))) {
            throw new IllegalArgumentException("Gender must be MALE, FEMALE or OTHER");
        }
        if (!DEPARTMENTS.contains(upper(r.getDepartment()))) {
            throw new IllegalArgumentException("Invalid department. Allowed: " + DEPARTMENTS);
        }
        if (!TYPES.contains(upper(r.getEmploymentType()))) {
            throw new IllegalArgumentException("Employment type must be FULL_TIME, PART_TIME or CONTRACT");
        }
        int age = Period.between(r.getDateOfBirth(), LocalDate.now()).getYears();
        if (age < 18) {
            throw new IllegalArgumentException("Employee must be at least 18 years old");
        }
    }

    private void checkDuplicates(EmployeeRequest r, String currentEmployeeId) {
        String email = normalize(r.getEmail());
        boolean emailExists = (currentEmployeeId == null)
                ? employeeRepository.existsByEmailIgnoreCase(email)
                : employeeRepository.existsByEmailIgnoreCaseAndEmployeeIdNot(email, currentEmployeeId);
        if (emailExists) {
            throw new DuplicateEmployeeException("Email is already registered");
        }

        boolean mobileExists = (currentEmployeeId == null)
                ? employeeRepository.existsByMobileNumber(r.getMobileNumber())
                : employeeRepository.existsByMobileNumberAndEmployeeIdNot(r.getMobileNumber(), currentEmployeeId);
        if (mobileExists) {
            throw new DuplicateEmployeeException("Mobile number is already registered");
        }
    }

    private String normalize(String value) {
        return value.trim().toLowerCase(Locale.ROOT);
    }

    private String upper(String value) {
        return value.trim().toUpperCase(Locale.ROOT);
    }

    private EmployeeResponse toResponse(Employee e) {
        return new EmployeeResponse(
                e.getEmployeeId(),
                e.getFirstName(),
                e.getLastName(),
                e.getEmail(),
                e.getMobileNumber(),
                e.getDateOfBirth(),
                e.getGender(),
                e.getDepartment(),
                e.getDesignation(),
                e.getSalary(),
                e.getJoiningDate(),
                e.getEmploymentType(),
                e.getExperience(),
                e.getSkills(),
                e.getPinCode(),
                e.getAddress(),
                e.getStatus()
        );
    }
}