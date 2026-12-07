package park.exception;
import java.util.*;

/**
 * Container for the custom exceptions used by the park system.
 */
public class ParkExceptions {
    /** Unchecked base class for all park business errors. */
    public static class ParkException extends RuntimeException { public ParkException(String msg) { super(msg); } }
    /** Thrown when a facility fails its inspection. */
    public static class InspectionFailedException extends ParkException { public InspectionFailedException(String msg) { super(msg); } }

    /** Checked exception carrying the list of problems found while loading a backup file. */
    public static class ParkLoadException extends Exception {
        private final List<String> problems;
        public ParkLoadException(String message, List<String> problems) { super(message); this.problems = new ArrayList<>(problems); }
        /** Prints the message followed by each recorded problem. */
        public void printAll() { System.out.println(getMessage()); problems.forEach(p -> System.out.println("  - " + p)); }
    }
}
