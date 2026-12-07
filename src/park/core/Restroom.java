package park.core;
import park.exception.ParkExceptions.*;
import park.model.*;

/**
 * A restroom facility. It can be inspected but has no queue,
 * no history and no rounds.
 */
public class Restroom implements AmusementProject.Inspectable {
    private final String name; private Types.FacilityState state = Types.FacilityState.IDLE;
    public Restroom(String name) { this.name = name; }
    @Override public String getFacilityName() { return name; }
    @Override public boolean isClosed() { return state == Types.FacilityState.MAINTENANCE; }
    @Override public void enterInspection() { state = Types.FacilityState.MAINTENANCE; }
    @Override public void exitInspection() { state = Types.FacilityState.IDLE; }
    /** Returns the current state (used when saving a backup). */
    public Types.FacilityState getState() { return state; }
    /** Restores the state after loading a backup. */
    public void restoreState(Types.FacilityState s) { this.state = s; }
    @Override public void recordInspectionResult(Staff staff, Types.InspectionLevel level, String detail) {
        System.out.printf("%s -> %s [%s] %s%n", staff.getName(), name, level, detail);
        if (level == Types.InspectionLevel.FAIL) throw new InspectionFailedException(name + " failed");
    }
    @Override public String toString() { return "Restroom[" + name + "]"; }
}
