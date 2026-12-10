package com.training.employee_management.dto;

import com.training.employee_management.model.Status;

import java.time.LocalDate;
import java.util.List;

public record EmployeeResponse(
        String employeeId,
        String firstName,
        String lastName,
        String email,
        String mobileNumber,
        LocalDate dateOfBirth,
        String gender,
        String department,
        String designation,
        Double salary,
        LocalDate joiningDate,
        String employmentType,
        Integer experience,
        List<String> skills,
        String pinCode,
        String address,
        Status status
) {
}