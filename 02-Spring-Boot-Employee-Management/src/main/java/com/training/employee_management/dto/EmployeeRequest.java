package com.training.employee_management.dto;

import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.util.List;

public class EmployeeRequest {
    @NotBlank(message="First name is required") @Size(min=2,max=50,message="First name must contain 2 to 50 characters")
    private String firstName;
    @NotBlank(message="Last name is required") @Size(min=2,max=50,message="Last name must contain 2 to 50 characters")
    private String lastName;
    @NotBlank(message="Email is required") @Email(message="Enter a valid email address")
    private String email;
    @NotBlank(message="Mobile number is required") @Pattern(regexp="^[0-9]{10}$",message="Mobile number must contain exactly 10 digits")
    private String mobileNumber;
    @NotNull(message="Date of birth is required") @Past(message="Date of birth must be in the past")
    private LocalDate dateOfBirth;
    @NotBlank(message="Gender is required") private String gender;
    @NotBlank(message="Department is required") private String department;
    @NotBlank(message="Designation is required") @Size(min=3,max=50,message="Designation must contain 3 to 50 characters")
    private String designation;
    @NotNull(message="Salary is required") @DecimalMin(value="10000.00",message="Salary must be at least 10000")
    private Double salary;
    @NotNull(message="Joining date is required") @FutureOrPresent(message="Joining date cannot be in the past")
    private LocalDate joiningDate;
    @NotBlank(message="Employment type is required") private String employmentType;
    @NotNull(message="Experience is required") @Min(value=0,message="Experience cannot be negative") @Max(value=40,message="Experience cannot exceed 40 years")
    private Integer experience;
    @NotEmpty(message="At least one skill is required") @Size(max=5,message="Maximum 5 skills are allowed")
    private List<@NotBlank(message="Skill cannot be blank") String> skills;
    @NotBlank(message="PIN code is required") @Pattern(regexp="^[0-9]{6}$",message="PIN code must contain exactly 6 digits")
    private String pinCode;
    @NotBlank(message="Address is required") @Size(min=10,max=200,message="Address must contain 10 to 200 characters")
    private String address;

    public String getFirstName(){return firstName;} public void setFirstName(String v){firstName=v;}
    public String getLastName(){return lastName;} public void setLastName(String v){lastName=v;}
    public String getEmail(){return email;} public void setEmail(String v){email=v;}
    public String getMobileNumber(){return mobileNumber;} public void setMobileNumber(String v){mobileNumber=v;}
    public LocalDate getDateOfBirth(){return dateOfBirth;} public void setDateOfBirth(LocalDate v){dateOfBirth=v;}
    public String getGender(){return gender;} public void setGender(String v){gender=v;}
    public String getDepartment(){return department;} public void setDepartment(String v){department=v;}
    public String getDesignation(){return designation;} public void setDesignation(String v){designation=v;}
    public Double getSalary(){return salary;} public void setSalary(Double v){salary=v;}
    public LocalDate getJoiningDate(){return joiningDate;} public void setJoiningDate(LocalDate v){joiningDate=v;}
    public String getEmploymentType(){return employmentType;} public void setEmploymentType(String v){employmentType=v;}
    public Integer getExperience(){return experience;} public void setExperience(Integer v){experience=v;}
    public List<String> getSkills(){return skills;} public void setSkills(List<String> v){skills=v;}
    public String getPinCode(){return pinCode;} public void setPinCode(String v){pinCode=v;}
    public String getAddress(){return address;} public void setAddress(String v){address=v;}
}