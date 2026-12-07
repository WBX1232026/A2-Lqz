package park.core;
import park.model.*;

/**
 * A mechanical ride such as a roller coaster. It needs an operator and
 * at least one waiting visitor before it can run.
 */
public class Ride extends AmusementProject implements AmusementProject.Inspectable {
    /** Category of the ride, e.g. "RollerCoaster". */
    private final String type;
    public Ride(int id, String name, int maxPerRound, String type) { super(id, name, maxPerRound); this.type = type; }
    @Override public String getSubType() { return type; }
    @Override protected String checkCanRun() { return getOperator() == null ? "no operator" : getQueueSize() == 0 ? "queue empty" : null; }
    @Override public String getFacilityName() { return getName(); }
    @Override public boolean isClosed() { return getState() == Types.FacilityState.MAINTENANCE; }
    @Override public String toString() { return "Ride[" + super.toString() + ", type=" + type + "]"; }
}
