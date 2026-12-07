package park.core;
import park.exception.ParkExceptions.*;
import park.model.*;
import java.util.*;

/**
 * Abstract base class for rides and shows. It owns the queue, the visitor
 * history, the facility state and the shared run logic (template method).
 */
public abstract class AmusementProject {
    /** Common contract for anything that can be inspected. */
    public interface Inspectable {
        String getFacilityName(); boolean isClosed(); void enterInspection(); void exitInspection();
        void recordInspectionResult(Staff staff, Types.InspectionLevel level, String detail);
    }

    protected final int projectId; protected final String name; protected final int maxPerRound;
    protected final Deque<Visitor> queue = new ArrayDeque<>();
    protected final List<Visitor> history = new ArrayList<>();
    protected Staff operator; protected int roundCount = 0, rejectedCount = 0;
    // volatile so state changes are visible to all threads.
    protected volatile Types.FacilityState state = Types.FacilityState.IDLE;

    protected AmusementProject(int id, String name, int maxPerRound) {
        if (name == null || name.isBlank() || maxPerRound <= 0) throw new IllegalArgumentException("Invalid project");
        this.projectId = id; this.name = name; this.maxPerRound = maxPerRound;
    }

    public int getProjectId() { return projectId; } public String getName() { return name; }
    public int getMaxPerRound() { return maxPerRound; } public Staff getOperator() { return operator; }
    public int getRoundCount() { return roundCount; } public int getRejectedCount() { return rejectedCount; }
    public int getQueueSize() { return queue.size(); } public int getHistorySize() { return history.size(); }
    /** Defensive copies so callers cannot corrupt the internal lists. */
    public List<Visitor> getHistorySnapshot() { return new ArrayList<>(history); }
    public List<Visitor> getQueueSnapshot() { return new ArrayList<>(queue); }
    public Types.FacilityState getState() { return state; }

    /** Subclass-specific attribute persisted to CSV (type for rides, title for shows). */
    public abstract String getSubType();

    /** Assigns the operator who must be present before the project can run. */
    public void assignOperator(Staff s) {
        if (s == null) { System.out.printf("%s: null operator ignored%n", name); return; }
        operator = s;
        System.out.printf("%s assigned %s%n", name, s.getName());
    }
    /** Adds a visitor to the queue unless they are already waiting somewhere. */
    public void enqueue(Visitor v) {
        if (v == null) { System.out.printf("%s: null visitor ignored%n", name); return; }
        if (v.isInQueue()) { System.out.printf("%s is already in a queue!%n", v.getName()); return; }
        queue.addLast(v); v.setInQueue(true);
        System.out.printf("%s joined %s (q=%d)%n", v.getName(), name, queue.size());
    }

    /** Removes and returns the visitor at the front of the queue. */
    public Visitor dequeueNext() {
        Visitor v = queue.pollFirst();
        if (v == null) System.out.printf("%s queue is empty%n", name);
        else { v.setInQueue(false); System.out.printf("Took %s from %s%n", v.getName(), name); }
        return v;
    }

    /** Prints the names of the visitors currently queued. */
    public void printQueue() { System.out.printf("%s queue (%d): %s%n", name, queue.size(), queue.stream().map(Visitor::getName).toList()); }
    protected void addHistory(Visitor v) { history.add(v); v.setInQueue(false); System.out.printf("%s added to history (total=%d)%n", v.getName(), history.size()); }
    /** Re-adds a served visitor during a backup restore (no console output). */
    public void restoreHistory(Visitor v) { history.add(v); v.setInQueue(false); }

    public void printHistory() { history.forEach(System.out::println); }
    public void printHistorySortedByAge() { history.stream().sorted().forEach(System.out::println); }
    public void printHistorySortedByNameThenAge() { history.stream().sorted(Visitor.BY_NAME_THEN_AGE).forEach(System.out::println); }

    /**
     * Template method for a single run: refuse if under maintenance or the
     * subclass reports a problem, otherwise serve up to maxPerRound visitors.
     *
     * @return the number of visitors served this round.
     */
    public final synchronized int runOneRound() {
        if (state == Types.FacilityState.MAINTENANCE) { refuse("under maintenance"); return 0; }
        String reason = checkCanRun();
        if (reason != null) { refuse(reason); return 0; }

        transitionTo(Types.FacilityState.RUNNING);
        try {
            int take = Math.min(maxPerRound, queue.size());
            List<Visitor> served = new ArrayList<>();
            for (int i = 0; i < take; i++) served.add(queue.pollFirst());
            for (Visitor v : served) addHistory(v);
            roundCount++;
            System.out.printf("%s round %d done, served %d%n", name, roundCount, served.size());
            return served.size();
        } finally { transitionTo(Types.FacilityState.IDLE); }
    }

    private void refuse(String reason) { rejectedCount++; System.out.printf("%s refused: %s%n", name, reason); }
    /** Subclass hook: returns an error message if a run must be refused, or null. */
    protected abstract String checkCanRun();
    protected void transitionTo(Types.FacilityState target) { if (state != target) this.state = target; }
    public void enterInspection() { transitionTo(Types.FacilityState.MAINTENANCE); }
    public void exitInspection() { transitionTo(Types.FacilityState.IDLE); }

    /** Records an inspection result and throws if the facility failed. */
    public void recordInspectionResult(Staff staff, Types.InspectionLevel level, String detail) {
        System.out.printf("%s -> %s [%s] %s%n", staff.getName(), name, level, detail);
        if (level == Types.InspectionLevel.FAIL) throw new InspectionFailedException(name + " inspection failed");
    }

    /** Restore helpers used when rebuilding a park from a backup file. */
    public void restoreRounds(int r) { this.roundCount = r; } public void restoreRejected(int r) { this.rejectedCount = r; }
    public void restoreState(Types.FacilityState s) { this.state = s; }
    @Override public String toString() { return String.format("%s[id=%d, %s, state=%s]", getClass().getSimpleName(), projectId, name, state); }
}
