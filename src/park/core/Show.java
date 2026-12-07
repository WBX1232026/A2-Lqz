package park.core;
import park.model.*;

/**
 * A stage show. It can run as long as an operator is assigned,
 * even with an empty audience.
 */
public class Show extends AmusementProject implements AmusementProject.Inspectable {
    /** Title of the show, e.g. "Fairy Tale". */
    private final String title;
    public Show(int id, String name, int maxPerRound, String title) { super(id, name, maxPerRound); this.title = title; }
    @Override public String getSubType() { return title; }
    @Override protected String checkCanRun() { return getOperator() == null ? "no operator" : null; }
    @Override public String getFacilityName() { return getName(); }
    @Override public boolean isClosed() { return getState() == Types.FacilityState.MAINTENANCE; }
    @Override public String toString() { return "Show[" + super.toString() + ", title=" + title + "]"; }
}
