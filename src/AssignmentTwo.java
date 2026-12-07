import park.core.*;
import park.exception.ParkExceptions;
import park.model.*;
import park.service.ParkFileService;
import park.demo.CourseDemo;

import java.util.*;
import java.util.concurrent.*;

/**
 * Main entry point for the amusement park management system.
 * Interactive console with menu options 1-10. Option 7 handles save/load,
 * option 10 runs the 8-part demonstration.
 */
public class AssignmentTwo {
    // The active park manager; replaced with the restored park after option 7 "Load".
    private static Park park = new Park("Happy Theme Park");
    private static final Scanner sc = new Scanner(System.in);
    private static final ParkFileService fileService = new ParkFileService();

    // Test data used by the demo
    private static Staff op1, inspector;
    private static Visitor v1, v2, v3;

    /**
     * Initialises the sample data, then loops on the main menu until the
     * user selects 0 or the input stream is closed.
     */
    public static void main(String[] args) throws Exception {
        initData();
        System.out.println(">> System ready. Entering interactive mode...\n");

        boolean running = true;
        while (running) {
            printMenu();
            int choice = readInt();
            if (choice == -1) break; // Handles EOF / closed stdin gracefully

            try {
                switch (choice) {
                    case 1 -> listVisitors();
                    case 2 -> createVisitor();
                    case 3 -> queueVisitor();
                    case 4 -> runProjects();
                    case 5 -> inspectFacility();
                    case 6 -> viewStatistics();
                    case 7 -> backupOrRestore();
                    case 8 -> runConcurrent();
                    case 9 -> CourseDemo.runAll();
                    case 10 -> runEightPartDemo();
                    case 0 -> running = false;
                    default -> System.out.println("  [Error] Invalid choice.");
                }
            } catch (Exception e) {
                System.out.println("  [System Error] " + e.getMessage());
            }

            // Pause after interactive options so the output stays readable;
            // the demos (9 and 10) return straight to the menu.
            if (running && choice != 9 && choice != 10) {
                System.out.print("\nPress Enter to return to menu...");
                try { sc.nextLine(); } catch (NoSuchElementException e) { break; } // EOF while waiting: exit cleanly
            }
        }
        System.out.println("System exited. Goodbye!");
    }

    /**
     * Prints the boxed main menu. Each line is one println call so the
     * layout stays perfectly aligned in the terminal.
     */
    private static void printMenu() {
        System.out.println("\n+--------------------------------------+");
        System.out.println("|       AMUSEMENT PARK CONSOLE         |");
        System.out.println("+--------------------------------------+");
        System.out.println("|  1. List all visitors                |");
        System.out.println("|  2. Register a new visitor           |");
        System.out.println("|  3. Add visitor to queue             |");
        System.out.println("|  4. Run one round (Ride/Show)        |");
        System.out.println("|  5. Perform facility inspection      |");
        System.out.println("|  6. View service statistics          |");
        System.out.println("|  7. Backup / Restore data            |");
        System.out.println("|  8. Concurrent run all projects      |");
        System.out.println("|  9. Run Module 4/5/6 course demos    |");
        System.out.println("| 10. Run 8-Part core demonstration    |");
        System.out.println("|  0. Exit system                      |");
        System.out.println("+--------------------------------------+");
        System.out.print("Choose an option: ");
    }

    /**
     * Reads an integer from the console, re-prompting until the input is valid.
     *
     * @return the entered value, or -1 if the input stream is closed (EOF).
     */
    private static int readInt() {
        try {
            while (!sc.hasNextInt()) {
                System.out.print("  [Error] Please enter a valid number: ");
                sc.next();
            }
            int val = sc.nextInt();
            sc.nextLine();
            return val;
        } catch (NoSuchElementException e) {
            return -1;
        }
    }

    /** Lists every visitor known to the park (registered, queued or in history). */
    private static void listVisitors() {
        Set<Visitor> allVisitors = park.getAllUniqueVisitors();
        if (allVisitors.isEmpty()) { System.out.println("  No visitors registered yet."); return; }
        System.out.println("  --- Visitor List ---");
        allVisitors.forEach(v -> System.out.println("  " + v));
    }

    /** Prompts for visitor details and registers a new visitor. */
    private static void createVisitor() {
        System.out.println("  --- Create Visitor ---");
        System.out.print("  ID: ");
        int id = readInt();
        System.out.print("  Name: ");
        String name = sc.nextLine().trim();
        System.out.print("  Age: ");
        int age = readInt();
        System.out.print("  Ticket (ADULT/CHILD/SENIOR/VIP): ");
        String tk = sc.nextLine().trim().toUpperCase();

        try {
            Visitor v = new Visitor(id, name, age, Types.TicketType.valueOf(tk));
            park.registerVisitor(v);
        } catch (Exception e) {
            System.out.println("  [Error] Invalid visitor details: " + e.getMessage());
        }
    }

    /** Lets the user pick a visitor and queue them for a chosen project. */
    private static void queueVisitor() {
        List<Visitor> allV = new ArrayList<>(park.getAllUniqueVisitors());
        if (allV.isEmpty()) { System.out.println("  [Error] No visitors available."); return; }

        System.out.println("  Select visitor to queue:");
        for (int i = 0; i < allV.size(); i++) System.out.println("  " + (i + 1) + ". " + allV.get(i));
        System.out.print("  Choice: ");
        int idx = readInt() - 1;

        if (idx >= 0 && idx < allV.size()) {
            // Pick the project from the live list so renamed backups still work
            AmusementProject proj = selectProject();
            if (proj != null) proj.enqueue(allV.get(idx));
        } else {
            System.out.println("  [Error] Invalid visitor.");
        }
    }

    /** Runs one round of the project selected by the user. */
    private static void runProjects() {
        AmusementProject proj = selectProject();
        if (proj != null) park.runProject(proj.getProjectId());
    }

    /** Lets the user pick a facility and record an inspection result for it. */
    private static void inspectFacility() {
        List<AmusementProject.Inspectable> targets = park.getInspectables();
        if (targets.isEmpty()) { System.out.println("  [Error] No facilities available."); return; }

        System.out.println("  Select facility to inspect:");
        for (int i = 0; i < targets.size(); i++) System.out.println("  " + (i + 1) + ". " + targets.get(i).getFacilityName());
        int idx = readInt() - 1;
        if (idx < 0 || idx >= targets.size()) { System.out.println("  [Error] Invalid facility."); return; }

        // The inspector is found by position, so restoring a backup without id 102 still works
        Staff staff = findInspector();
        if (staff == null) { System.out.println("  [Error] No staff member is available to inspect."); return; }

        System.out.print("  Result (PASS/WARNING/FAIL): ");
        String lvl = sc.nextLine().trim().toUpperCase();
        try {
            Types.InspectionLevel level = Types.InspectionLevel.valueOf(lvl);
            new InspectionService().performInspection(staff, targets.get(idx), level, "Routine");
            System.out.println("  [Success] Inspection completed.");
        } catch (Exception e) {
            System.out.println("  [Warning] " + e.getMessage() + " (Facility restored)");
        }
    }

    /** Prints per-project service counts and the global served total. */
    private static void viewStatistics() {
        System.out.println("  --- Service Statistics ---");
        park.printServiceCounts();
        park.distinctVisitorCount();
        System.out.println("  Global Served: " + park.getGlobalServed());
    }

    /** Saves the park to a CSV file or restores it from one. */
    private static void backupOrRestore() {
        System.out.println("  1. Save  2. Load");
        int choice = readInt();
        String path = "park_backup.csv";
        if (choice == 1) {
            fileService.save(park, path);
        } else if (choice == 2) {
            try {
                Park restored = fileService.load(path);
                park = restored;
                System.out.println("  [Success] Restored park: " + park.getName() + " (" + park.getAllProjects().size() + " projects)");
            } catch (ParkExceptions.ParkLoadException e) {
                System.out.println("  [Error] Load failed:");
                e.printAll();
            }
        }
    }

    /**
     * Runs one round of every Ride/Show at the same time using a fixed
     * thread pool, and reports how many visitors this run added globally.
     */
    private static void runConcurrent() {
        System.out.println("  --- Concurrent Execution ---");
        int baseline = park.getGlobalServed();

        ExecutorService pool = Executors.newFixedThreadPool(2);
        List<Callable<Void>> tasks = new ArrayList<>();
        // One task per Ride/Show project
        for (AmusementProject p : park.getAllProjects()) {
            if (p instanceof Ride || p instanceof Show) {
                tasks.add(() -> {
                    park.runProject(p.getProjectId());
                    return null;
                });
            }
        }
        try {
            // Block until every task has finished
            for (Future<Void> f : pool.invokeAll(tasks)) f.get();
        } catch (Exception e) {
            System.out.println("  [Error] " + e.getMessage());
        } finally {
            pool.shutdown();
        }
        System.out.println("  -> Global Served: " + park.getGlobalServed() + " (this run added " + (park.getGlobalServed() - baseline) + ")");
    }

    /**
     * Runs the 8-part core demonstration:
     * 1 model & sorting, 2 projects & inspection, 3 queue operations,
     * 4 history & sorting, 5 run logic, 6 statistics,
     * 7 backup & restore, 8 concurrent execution.
     */
    private static void runEightPartDemo() {
        System.out.println("\n==========================================");
        System.out.println("      START 8-PART CORE DEMONSTRATION     ");
        System.out.println("==========================================");

        // Part 1: model classes and sorting visitors by age
        System.out.println("\n>> Part 1: Model people & Sorting");
        System.out.println("  " + op1 + "\n  " + v1 + "\n  " + v2);
        List<Visitor> sorted = new ArrayList<>(park.getAllUniqueVisitors());
        Collections.sort(sorted);
        System.out.println("  [Sorted by age]: " + sorted);

        // Part 2: locate a Ride and the Toilet by type, then inspect the ride
        System.out.println("\n>> Part 2: Projects & Inspection");
        AmusementProject c = park.getAllProjects().stream().filter(p -> p instanceof Ride).findFirst().orElse(null);
        String toiletName = park.getInspectables().stream()
                .filter(i -> i instanceof Restroom)
                .map(AmusementProject.Inspectable::getFacilityName)
                .findFirst().orElse("Unknown");
        System.out.println("  " + c + "\n  " + toiletName);
        Staff demoInspector = findInspector();
        if (c != null && demoInspector != null) {
            new InspectionService().performInspection(demoInspector, (AmusementProject.Inspectable) c, Types.InspectionLevel.PASS, "Check");
        } else {
            System.out.println("  [Warning] Ride or inspector not available; inspection skipped.");
        }

        // Part 3: enqueue two visitors, then dequeue the first one
        System.out.println("\n>> Part 3: Queue Operations");
        if (c != null) {
            c.enqueue(v1); c.enqueue(v2);
            c.printQueue(); c.dequeueNext(); c.printQueue();
        }

        // Part 4: serve a round and print the history in three sort orders
        System.out.println("\n>> Part 4: History & Sorting");
        if (c != null) {
            park.runProject(c.getProjectId());
            c.printHistory(); c.printHistorySortedByAge(); c.printHistorySortedByNameThenAge();
        }

        // Part 5: the Show runs even with no audience; the Ride refuses while under inspection
        System.out.println("\n>> Part 5: Run Logic (Show run, Ride closed)");
        AmusementProject s = park.getAllProjects().stream().filter(p -> p instanceof Show).findFirst().orElse(null);
        if (s != null) park.runProject(s.getProjectId());
        if (c != null) {
            c.enterInspection(); park.runProject(c.getProjectId()); c.exitInspection();
        }

        // Part 6: per-project statistics and the distinct visitor count
        System.out.println("\n>> Part 6: Park Management Statistics");
        park.printServiceCounts(); System.out.println("  [Distinct Visitors]: " + park.distinctVisitorCount());

        // Part 7: save to CSV, load it back and verify the restored state
        System.out.println("\n>> Part 7: Backup & Restore");
        String filePath = "park_backup_demo.csv"; fileService.save(park, filePath);
        try {
            Park p = fileService.load(filePath);
            System.out.println("  [Restored Projects]: " + p.getAllProjects().size());
            verifyRestore(park, p);
        } catch (Exception e) { System.out.println("  [Restore Error] " + e.getMessage()); }

        // Part 8: run all projects concurrently and self-check the global counter
        System.out.println("\n>> Part 8: Concurrent Execution");
        if (s != null) s.enqueue(v1);
        runConcurrent();
        int totalHist = 0;
        for (AmusementProject p : park.getAllProjects()) totalHist += p.getHistorySize();
        boolean ok = park.getGlobalServed() == totalHist;
        System.out.println("  [Self-Check] Global Counter (" + park.getGlobalServed() + ") vs Total History (" + totalHist + ") -> " + (ok ? "PASS" : "FAIL"));

        System.out.println("\n==========================================");
        System.out.println("      8-PART DEMONSTRATION ENDED          ");
        System.out.println("==========================================\n");
    }

    /** Creates the sample staff, visitors and projects used at startup. */
    private static void initData() {
        op1 = new Staff(101, "Zhang San", 32, "Operator");
        inspector = new Staff(102, "Li Si", 45, "Inspector");
        v1 = new Visitor(201, "Xiao Ming", 12, Types.TicketType.CHILD);
        v2 = new Visitor(202, "Xiao Hong", 22, Types.TicketType.ADULT);
        v3 = new Visitor(203, "Old Wang", 65, Types.TicketType.SENIOR);

        Ride coaster = new Ride(park.allocProjectId(), "Coaster", 3, "RollerCoaster");
        Show dramaShow = new Show(park.allocProjectId(), "Stage Show", 4, "Fairy Tale");
        Restroom eastRest = new Restroom("Toilet");

        coaster.assignOperator(op1); dramaShow.assignOperator(op1);
        park.registerProject(coaster); park.registerProject(dramaShow);
        park.registerInspectable(eastRest);
        park.registerStaff(op1); park.registerStaff(inspector);

        park.registerVisitor(v1); park.registerVisitor(v2); park.registerVisitor(v3);

        // Serve one initial round so the park starts with some history data
        coaster.enqueue(v1); park.runProject(coaster.getProjectId());
    }

    /** Compares the original park with the restored one and reports PASS or the list of mismatches. */
    private static void verifyRestore(Park original, Park restored) {
        List<String> failures = new ArrayList<>();
        if (!original.getName().equals(restored.getName())) failures.add("park name");
        if (original.getGlobalServed() != restored.getGlobalServed()) failures.add("global served");
        if (original.getAllUniqueVisitors().size() != restored.getAllUniqueVisitors().size()) failures.add("visitor count");
        if (original.getAllStaff().size() != restored.getAllStaff().size()) failures.add("staff count");
        if (original.getAllProjects().size() != restored.getAllProjects().size()) failures.add("project count");
        for (AmusementProject source : original.getAllProjects()) {
            AmusementProject copy = restored.findById(source.getProjectId());
            if (copy == null) { failures.add("missing project " + source.getName()); continue; }
            if (source.getRoundCount() != copy.getRoundCount()) failures.add(source.getName() + " rounds");
            if (source.getRejectedCount() != copy.getRejectedCount()) failures.add(source.getName() + " rejected");
            if (source.getQueueSize() != copy.getQueueSize()) failures.add(source.getName() + " queue size");
            if (source.getHistorySize() != copy.getHistorySize()) failures.add(source.getName() + " history size");
            if (!source.getState().equals(copy.getState())) failures.add(source.getName() + " state");
            String sourceOperator = source.getOperator() == null ? "-" : String.valueOf(source.getOperator().getId());
            String copyOperator = copy.getOperator() == null ? "-" : String.valueOf(copy.getOperator().getId());
            if (!sourceOperator.equals(copyOperator)) failures.add(source.getName() + " operator");
        }
        if (failures.isEmpty()) {
            System.out.println("  [Verification]: PASS - name, counters, staff, projects, queues, history and operators all match.");
        } else {
            System.out.println("  [Verification]: FAIL - " + failures);
        }
    }

    /** Returns the inspector; falls back to the first staff member with a notice. */
    private static Staff findInspector() {
        for (Staff member : park.getAllStaff()) {
            if (member.getPosition().toLowerCase(Locale.ROOT).contains("inspect")) return member;
        }
        Staff fallback = park.getAllStaff().stream().findFirst().orElse(null);
        if (fallback != null) {
            System.out.println("  [Notice] No inspector found; " + fallback.getName() + " (" + fallback.getPosition() + ") will perform the inspection.");
        }
        return fallback;
    }

    /** Prints the projects and returns the selected one, or null when there is no valid choice. */
    private static AmusementProject selectProject() {
        List<AmusementProject> projects = new ArrayList<>(park.getAllProjects());
        if (projects.isEmpty()) { System.out.println("  [Error] No projects available."); return null; }
        System.out.println("  Select project:");
        for (int i = 0; i < projects.size(); i++) System.out.println("  " + (i + 1) + ". " + projects.get(i).getName());
        System.out.print("  Choice: ");
        int index = readInt() - 1;
        if (index < 0 || index >= projects.size()) { System.out.println("  [Error] Invalid project."); return null; }
        return projects.get(index);
    }
}
