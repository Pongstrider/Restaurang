package se.storgatan.schema.dto;

import se.storgatan.schema.entity.Employee;

public class EmployeeDto {

    public String id;
    public String name;

    public EmployeeDto() {}

    public static EmployeeDto from(Employee e) {
        if (e == null) return null;
        EmployeeDto dto = new EmployeeDto();
        dto.id = e.getId().toString();
        dto.name = e.getName();
        return dto;
    }
}
