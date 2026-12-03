package com.training.employee_management.dto;

import java.time.LocalDate;
import java.util.List;

public record EmployeeResponse(Integer employeeId, String firstName, String lastName,
        String email, String mobileNumber, LocalDate dateOfBirth, String gender,
        String department, String designation, Double salary, LocalDate joiningDate,
        String employmentType, Integer experience, List<String> skills,
        String pinCode, String address) {}