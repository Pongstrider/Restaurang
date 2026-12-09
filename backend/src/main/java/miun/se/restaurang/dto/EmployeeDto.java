package miun.se.restaurang.dto;

public class EmployeeDto {
    private String id;
    private String name;
    private String role;
    private String email;

    public EmployeeDto() {}

    public EmployeeDto(String id, String name) {
        this.id = id;
        this.name = name;
    }

    public EmployeeDto(String id, String name, String role) {
        this.id = id;
        this.name = name;
        this.role = role;
    }

    public EmployeeDto(String id, String name, String role, String email) {
        this(id, name, role);
        this.email = email;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
}
