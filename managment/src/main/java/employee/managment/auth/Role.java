package employee.managment.auth;

public enum Role {
    HR,
    EMPLOYEE;

    public String asAuthority() {
        return "ROLE_" + name();
    }
}
