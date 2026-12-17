package se.storgatan.schema.domain;

import java.util.Objects;

public abstract class ReleaseTarget {
    private ReleaseTarget() {}

    public static final class All extends ReleaseTarget {
        public static final All INSTANCE = new All();
        private All() {}

        @Override
        public boolean equals(Object o) { return o instanceof All; }

        @Override
        public int hashCode() { return 1; }

        @Override
        public String toString() { return "ReleaseTarget.All"; }
    }

    public static final class Colleague extends ReleaseTarget {
        private final String employeeId;

        public Colleague(String employeeId) { this.employeeId = employeeId; }

        public String getEmployeeId() { return employeeId; }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof Colleague)) return false;
            return Objects.equals(employeeId, ((Colleague) o).employeeId);
        }

        @Override
        public int hashCode() { return Objects.hash(employeeId); }

        @Override
        public String toString() { return "ReleaseTarget.Colleague(" + employeeId + ")"; }
    }
}
