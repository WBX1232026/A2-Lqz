package park.core;
import park.model.*;

/**
 * Service that runs an inspection on any Inspectable facility:
 * enters maintenance mode, records the result, then exits maintenance.
 */
public class InspectionService {
    public void performInspection(Staff staff, AmusementProject.Inspectable target, Types.InspectionLevel level, String detail) {
        System.out.printf("%s inspecting %s%n", staff.getName(), target.getFacilityName());
        target.enterInspection();
        try { target.recordInspectionResult(staff, level, detail); }
        finally { target.exitInspection(); } // Always leave maintenance mode, even on failure
    }
}
