package park.model;

/**
 * Enumerations shared across the park system.
 */
public class Types {
    /** Ticket categories a visitor can buy. */
    public enum TicketType { ADULT, CHILD, SENIOR, VIP }
    /** Life-cycle states of a facility or project. */
    public enum FacilityState { IDLE, RUNNING, MAINTENANCE }
    /** Possible outcomes of a facility inspection. */
    public enum InspectionLevel { PASS, WARNING, FAIL }
}
