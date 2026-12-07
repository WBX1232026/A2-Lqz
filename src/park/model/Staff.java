package park.model;
import java.util.Objects;

/**
 * A park employee such as an operator or an inspector.
 * Staff members are identified by their ID.
 */
public class Staff {
    private final int id; private final String name; private final int age; private final String position;

    /** Creates a staff member; the ID must be positive and the age between 18 and 70. */
    public Staff(int id, String name, int age, String position) {
        if (id <= 0 || name == null || name.isBlank() || age < 18 || age > 70)
            throw new IllegalArgumentException("Invalid staff");
        this.id = id; this.name = name; this.age = age; this.position = position;
    }
    public int getId() { return id; } public String getName() { return name; }
    public int getAge() { return age; } public String getPosition() { return position; }

    @Override public boolean equals(Object o) { return this == o || (o instanceof Staff && id == ((Staff) o).id); }
    @Override public int hashCode() { return Objects.hash(id); }
    @Override public String toString() { return String.format("Staff[ID=%d, name=%s, age=%d, position=%s]", id, name, age, position); }
}
