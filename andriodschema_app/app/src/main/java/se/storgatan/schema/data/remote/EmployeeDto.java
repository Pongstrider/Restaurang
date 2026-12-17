package se.storgatan.schema.data.remote;

import se.storgatan.schema.domain.Employee;

public class EmployeeDto {
    private String id;
    private String name;

    public String getId() { return id; }
    public String getName() { return name; }

    public Employee toDomain() { return new Employee(id, name); }
}
