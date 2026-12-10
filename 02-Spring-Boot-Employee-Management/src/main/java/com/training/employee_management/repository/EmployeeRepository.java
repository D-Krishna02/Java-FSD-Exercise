package com.training.employee_management.repository;

import com.training.employee_management.model.Employee;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

public interface EmployeeRepository extends MongoRepository<Employee, String> {

    Optional<Employee> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCaseAndEmployeeIdNot(String email, String employeeId);

    boolean existsByMobileNumber(String mobileNumber);

    boolean existsByMobileNumberAndEmployeeIdNot(String mobileNumber, String employeeId);

    List<Employee> findByDepartment(String department);

    List<Employee> findByEmploymentType(String employmentType);
}