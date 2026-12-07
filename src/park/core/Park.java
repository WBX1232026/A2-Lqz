package park.core;
import park.model.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Central manager of the park: holds all projects, staff, inspectable
 * facilities and registered visitors, and owns the global served counter
 * plus the project ID sequence.
 */
public class Park {
    private final String name;
    private final Map<Integer, AmusementProject> projects = new LinkedHashMap<>();
    /** Total visitors served across all projects; thread-safe for concurrent runs. */
    private final AtomicInteger globalServed = new AtomicInteger();
    private final List<AmusementProject.Inspectable> inspectables = new ArrayList<>();
    private final Map<Integer, Staff> allStaff = new LinkedHashMap<>();
    private final Set<Visitor> registeredVisitors = new LinkedHashSet<>();
    private int nextProjectId = 1000;

    public Park(String name) { this.name = name; }

    /** Adds a project (Ride or Show) to the park. */
    public void registerProject(AmusementProject p) { projects.put(p.getProjectId(), p); System.out.println("Registered " + p.getName()); }
    /** Adds an inspectable facility such as a Restroom. */
    public void registerInspectable(AmusementProject.Inspectable i) { inspectables.add(i); }
    /** Returns a defensive copy of the inspectable facility list. */
    public List<AmusementProject.Inspectable> getInspectables() { return new ArrayList<>(inspectables); }
    /** Registers a visitor, rejecting duplicates by ID. */
    public void registerVisitor(Visitor v) { if (registeredVisitors.add(v)) System.out.println("Visitor added: " + v); else System.out.println("Visitor already exists."); }
    /** Registers a staff member, keyed by ID. */
    public void registerStaff(Staff s) { allStaff.put(s.getId(), s); }

    /** Finds a project by its ID, or null if it does not exist. */
    public AmusementProject findById(int id) { return projects.get(id); }
    /** Finds a project by name (case-insensitive), or null if it does not exist. */
    public AmusementProject findByName(String n) { return projects.values().stream().filter(p -> p.getName().equalsIgnoreCase(n)).findFirst().orElse(null); }
    /** Finds a staff member by ID, or null if unknown. */
    public Staff findStaffById(int id) { return allStaff.get(id); }
    /** Returns a defensive copy of all staff members. */
    public Collection<Staff> getAllStaff() { return new ArrayList<>(allStaff.values()); }

    /** Returns the next project ID without consuming it (safe to call while saving). */
    public int peekNextProjectId() { return nextProjectId; }
    /** Returns and consumes the next project ID (used when creating new projects). */
    public int allocProjectId() { return nextProjectId++; }
    /** Restores the ID sequence after loading a backup. */
    public void setNextProjectId(int id) { this.nextProjectId = id; }

    /** Collects every visitor known to the park, including queued and historical ones. */
    public Set<Visitor> getAllUniqueVisitors() {
        Set<Visitor> all = new LinkedHashSet<>(registeredVisitors);
        for (AmusementProject p : projects.values()) {
            all.addAll(p.getHistorySnapshot());
            all.addAll(p.getQueueSnapshot());
        }
        return all;
    }

    /** Returns a defensive copy of all projects. */
    public Collection<AmusementProject> getAllProjects() { return new ArrayList<>(projects.values()); }
    public int getGlobalServed() { return globalServed.get(); }
    public void setGlobalServed(int val) { globalServed.set(val); }
    public String getName() { return name; }

    public void printServiceCounts() {
        for (AmusementProject p : projects.values())
            System.out.printf("  %s -> %d visits, %d rounds%n", p.getName(), p.getHistorySize(), p.getRoundCount());
    }

    public int distinctVisitorCount() {
        Set<Visitor> all = getAllUniqueVisitors();
        System.out.printf("Distinct visitors: %d%n", all.size());
        return all.size();
    }

    /** Runs one round of the given project and accumulates the served count. */
    public int runProject(int projectId) {
        AmusementProject proj = findById(projectId);
        if (proj == null) return 0;
        int served = proj.runOneRound();
        globalServed.addAndGet(served);
        return served;
    }

    /** Rebuilds a park instance from data loaded from a backup file. */
    public static Park restore(String name, List<AmusementProject> loaded, List<Staff> staff, List<Visitor> visitors, int nextId, int served) {
        Park park = new Park(name);
        for (AmusementProject p : loaded) park.projects.put(p.getProjectId(), p);
        for (Staff s : staff) park.registerStaff(s);
        for (Visitor v : visitors) park.registerVisitor(v);
        park.setNextProjectId(nextId);
        park.setGlobalServed(served);
        return park;
    }
}
