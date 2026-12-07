package park.model;
import java.util.Objects;
import java.util.Comparator;

/**
 * A park visitor. Visitors are ordered by age (natural order) and are
 * considered equal when their IDs match.
 */
public class Visitor implements Comparable<Visitor> {
    private final int id; private final String name; private final int age;
    private final Types.TicketType ticketType; private boolean inQueue = false;

    /** Creates a visitor with a specific ticket type. */
    public Visitor(int id, String name, int age, Types.TicketType ticketType) {
        if (id <= 0 || name == null || name.isBlank() || age < 0 || age > 120)
            throw new IllegalArgumentException("Invalid visitor");
        this.id = id; this.name = name; this.age = age; this.ticketType = Objects.requireNonNull(ticketType);
    }
    /** Creates a visitor with the default ADULT ticket. */
    public Visitor(int id, String name, int age) { this(id, name, age, Types.TicketType.ADULT); }

    public int getId() { return id; } public String getName() { return name; } public int getAge() { return age; }
    public Types.TicketType getTicketType() { return ticketType; } public boolean isInQueue() { return inQueue; }
    /** Marks whether this visitor is currently waiting in a project queue. */
    public void setInQueue(boolean inQueue) { this.inQueue = inQueue; }

    /** Natural ordering: youngest visitor first. */
    @Override public int compareTo(Visitor o) { return Integer.compare(age, o.age); }
    /** Alternative ordering: by name, then by age. */
    public static final Comparator<Visitor> BY_NAME_THEN_AGE =
            Comparator.comparing(Visitor::getName).thenComparingInt(Visitor::getAge);

    /** Visitors are identified by ID only. */
    @Override public boolean equals(Object o) { return this == o || (o instanceof Visitor && id == ((Visitor) o).id); }
    @Override public int hashCode() { return Objects.hash(id); }
    @Override public String toString() { return String.format("Visitor[ID=%d, name=%s, age=%d, ticket=%s]", id, name, age, ticketType); }
}
