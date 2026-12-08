package manager;

import exception.ArrayFullException;
import exception.InvalidInputException;
import exception.NotFoundException;
import exception.UnauthorizedException;
import model.LostFoundPost;
import model.Post;
import model.SecondHandPost;
import model.Student;
import model.TeamPost;
import model.User;
import util.FileManager;
import util.TextUtil;

/**
 * Keeps ALL posts (teams, lost & found, second-hand) in ONE Post[] array.
 * Because every subclass overrides toFileLine(), matches(), close() and isOpen(),
 * this class can save, search and close any post without knowing its type.
 *
 * Type groups used by the screens: "TEAM", "LOSTFOUND" (LOST + FOUND), "SALE", "ALL".
 */
public class PostManager {
    private static final int MAX_POSTS = 500;

    private Post[] posts = new Post[MAX_POSTS];
    private int postCount = 0;
    private int nextNumber = 1;       // used to make the next ID (P0001, P0002, ...)

    // ---------- file I/O ----------

    /** Reads the saved lines from the txt file into the array(s) and sets the counter(s). */
    public void load() {
        postCount = 0;
        nextNumber = 1;
        String[] lines = FileManager.readLines(FileManager.POSTS_FILE);
        for (int i = 0; i < lines.length; i++) {
            Post p = parsePost(TextUtil.fields(lines[i]));
            if (p != null && postCount < MAX_POSTS) {
                posts[postCount] = p;
                postCount++;
                updateNextNumber(p.getId());
            }
        }
    }

    /** Creates the right subclass from the first field of the line. */
    private Post parsePost(String[] f) {
        try {
            if (f[0].equals("TEAM") && f.length >= 13) {
                return new TeamPost(f[1], f[2], f[3], f[4], f[5], f[6], f[7], f[8], f[9], f[10],
                    Integer.parseInt(f[11]), Integer.parseInt(f[12]));
            }
            if ((f[0].equals("LOST") || f[0].equals("FOUND")) && f.length >= 11) {
                return new LostFoundPost(f[0], f[1], f[2], f[3], f[4], f[5], f[6], f[7], f[8], f[9], f[10]);
            }
            if (f[0].equals("SALE") && f.length >= 12) {
                return new SecondHandPost(f[1], f[2], f[3], f[4], f[5], f[6],
                    Double.parseDouble(f[7]), f[8], f[9], f[10], f[11]);
            }
        } catch (NumberFormatException e) {
            // a number field is broken: fall through and skip this line
        }
        System.out.println("[PostManager] Skipped a broken line in posts.txt");
        return null;
    }

    /** Keeps the next ID above every loaded ID. */
    private void updateNextNumber(String id) {
        try {
            int n = Integer.parseInt(id.substring(1));
            if (n >= nextNumber) {
                nextNumber = n + 1;
            }
        } catch (NumberFormatException | StringIndexOutOfBoundsException e) {
            // ID not in the P0001 format: ignore
        }
    }

    /** Writes every stored object back to its txt file. */
    public void save()
            throws exception.SaveFailedException {
        String[] lines = new String[postCount];
        for (int i = 0; i < postCount; i++) {
            lines[i] = posts[i].toFileLine();       // each subclass writes its own format
        }
        FileManager.writeLines(FileManager.POSTS_FILE, lines, postCount);
    }

    /** The next free ID, e.g. the number after the highest one. */
    private String newId() {
        String id = String.format("P%04d", nextNumber);
        nextNumber++;
        return id;
    }

    /** Adds a post at the end of the array and increases the counter. */
    private void addToArray(Post p) throws ArrayFullException, exception.SaveFailedException {
        if (postCount == MAX_POSTS) {
            throw new ArrayFullException("No more posts can be added (max " + MAX_POSTS + ").");
        }
        posts[postCount] = p;
        postCount++;
        save();
    }

    // ---------- create ----------

    public static final String[] TEAM_CATEGORIES = { "Hackathon", "Business", "Design", "Engineering", "Other" };

    /** Needs a complete profile and an existing competition (eventId from events.txt). */
    public TeamPost createTeamPost(Student owner, String teamName, String category, String eventId, String description,
                                   String skillsNeeded, String availability, int maxMembers)
            throws InvalidInputException, ArrayFullException, exception.SaveFailedException {
        UserManager.requireCompleteProfile(owner);
        String t = TextUtil.requireText("Team name", teamName, 60);
        String cat = TextUtil.requireText("Category", category, 20);
        if (!TextUtil.listContains(TEAM_CATEGORIES, cat)) {
            throw new InvalidInputException("Category must be one of: Hackathon, Business, Design, Engineering, Other.");
        }
        String ev = TextUtil.requireText("Competition", eventId, 10);
        String d = TextUtil.optionalText("About the idea", description, 300);
        String sk = TextUtil.requireText("Skills needed", skillsNeeded, 150);
        String av = TextUtil.requireText("Availability", availability, 60);
        if (maxMembers < 2 || maxMembers > 10) {
            throw new InvalidInputException("Team size must be between 2 and 10 (including you).");
        }
        TeamPost p = new TeamPost(newId(), owner.getId(), t, d, "OPEN", TextUtil.today(), cat, ev, sk, av, maxMembers, 1);
        addToArray(p);
        return p;
    }

    /** kind must be "LOST" or "FOUND". The date it was lost/found cannot be in the future. */
    public LostFoundPost createLostFoundPost(Student owner, String kind, String title, String category,
                                             String location, String dateFound, String description)
            throws InvalidInputException, ArrayFullException, exception.SaveFailedException {
        String k = kind == null ? "" : kind.trim().toUpperCase();
        if (!k.equals("LOST") && !k.equals("FOUND")) {
            throw new InvalidInputException("Report type must be Lost or Found.");
        }
        String t = TextUtil.requireText("Item title", title, 60);
        String c = TextUtil.requireText("Category", category, 30);
        String l = TextUtil.requireText("Location", location, 60);
        java.time.LocalDate day = TextUtil.parseDate(dateFound);
        if (day.isAfter(java.time.LocalDate.now())) {
            throw new InvalidInputException("The date cannot be in the future.");
        }
        String d = TextUtil.optionalText("Description", description, 300);
        LostFoundPost p = new LostFoundPost(k, newId(), owner.getId(), t, d, "OPEN", TextUtil.today(), c, l, day.toString(), "");
        addToArray(p);
        return p;
    }

    /** Checks every field and publishes an item for sale. */
    public SecondHandPost createSalePost(Student owner, String title, String description, double price,
                                         String condition, String category, String pickupLocation)
            throws InvalidInputException, ArrayFullException, exception.SaveFailedException {
        String t = TextUtil.requireText("Item name", title, 60);
        String d = TextUtil.optionalText("Description", description, 300);
        if (!Double.isFinite(price) || price <= 0 || price > 100000) {
            throw new InvalidInputException("Price must be more than RM 0 and at most RM 100000.");
        }
        String c = TextUtil.requireText("Condition", condition, 20);
        String cat = TextUtil.requireText("Category", category, 30);
        String pl = TextUtil.requireText("Pickup location", pickupLocation, 60);
        SecondHandPost p = new SecondHandPost(newId(), owner.getId(), t, d, "AVAILABLE", TextUtil.today(), price, c, cat, pl, "");
        addToArray(p);
        return p;
    }

    /** Stores the uploaded photo's file name on a lost/found or sale post. */
    public void setPhoto(Post p, String fileName)
            throws exception.SaveFailedException {
        if (p instanceof LostFoundPost) {
            ((LostFoundPost) p).setPhoto(fileName);
        } else if (p instanceof SecondHandPost) {
            ((SecondHandPost) p).setPhoto(fileName);
        }
        save();
    }

    /** Teams filtered by keyword and category ("" or "All" = any). Newest first. */
    public Post[] searchTeams(String keyword, String category) {
        Post[] all = search("TEAM", keyword);
        int n = 0;
        for (int i = 0; i < all.length; i++) {
            if (TextUtil.isBlank(category) || category.equals("All") || ((TeamPost) all[i]).getCategory().equalsIgnoreCase(category)) {
                n++;
            }
        }
        Post[] result = new Post[n];
        int k = 0;
        for (int i = 0; i < all.length; i++) {
            if (TextUtil.isBlank(category) || category.equals("All") || ((TeamPost) all[i]).getCategory().equalsIgnoreCase(category)) {
                result[k] = all[i];
                k++;
            }
        }
        return result;
    }

    /** Count of teams that were confirmed (FORMED), for the report. */
    public int countFormedTeams() {
        int n = 0;
        for (int i = 0; i < postCount; i++) {
            if (posts[i].getStatus().equals("FORMED")) {
                n++;
            }
        }
        return n;
    }

    // ---------- find / search ----------

    /** Position in the array found with a loop, or -1. */
    private int indexOf(String id) {
        for (int i = 0; i < postCount; i++) {
            if (posts[i].getId().equalsIgnoreCase(id.trim())) {
                return i;
            }
        }
        return -1;
    }

    /** The post with this ID, or NotFoundException. */
    public Post findById(String id) throws NotFoundException {
        if (TextUtil.isBlank(id) || indexOf(id) == -1) {
            throw new NotFoundException("No post with ID " + id + ".");
        }
        return posts[indexOf(id)];
    }

    /** True if the post belongs to this page (TEAM, LOSTFOUND, SALE or ALL). */
    private boolean inGroup(Post p, String group) {
        if (group == null || group.equals("ALL")) {
            return true;
        }
        if (group.equals("LOSTFOUND")) {
            return p instanceof LostFoundPost;
        }
        return p.getType().equals(group);
    }

    /** Finds a post and checks it belongs to the expected group (so "mark sold" cannot close a team). */
    private Post findInGroup(String id, String group) throws NotFoundException, InvalidInputException {
        Post p = findById(id);
        if (!inGroup(p, group)) {
            throw new InvalidInputException("Post " + p.getId() + " is not a " + group + " post.");
        }
        return p;
    }

    /** Keyword search in one group. Newest first. Two loops: count, then fill an exact-size array. */
    public Post[] search(String group, String keyword) {
        int n = 0;
        for (int i = 0; i < postCount; i++) {
            if (inGroup(posts[i], group) && posts[i].matches(keyword)) {
                n++;
            }
        }
        Post[] result = new Post[n];
        int k = 0;
        for (int i = 0; i < postCount; i++) {
            if (inGroup(posts[i], group) && posts[i].matches(keyword)) {
                result[k] = posts[i];
                k++;
            }
        }
        sortNewestFirst(result);
        return result;
    }

    /** Lost & found filter: keyword, location and status (blank = any). */
    public Post[] searchLostFound(String keyword, String location, String status) {
        Post[] all = search("LOSTFOUND", keyword);
        int n = 0;
        for (int i = 0; i < all.length; i++) {
            if (lostFoundFilter((LostFoundPost) all[i], location, status)) {
                n++;
            }
        }
        Post[] result = new Post[n];
        int k = 0;
        for (int i = 0; i < all.length; i++) {
            if (lostFoundFilter((LostFoundPost) all[i], location, status)) {
                result[k] = all[i];
                k++;
            }
        }
        return result;
    }

    /** True if the post fits the chosen place and status. */
    private boolean lostFoundFilter(LostFoundPost p, String location, String status) {
        boolean locOk = TextUtil.isBlank(location) || TextUtil.containsIgnoreCase(p.getLocation(), location);
        boolean statusOk = TextUtil.isBlank(status) || p.getStatus().equalsIgnoreCase(status.trim());
        return locOk && statusOk;
    }

    /** Market search: keyword and max price (0 = no limit). Cheapest first. */
    public Post[] searchMarket(String keyword, double maxPrice) {
        Post[] all = search("SALE", keyword);
        int n = 0;
        for (int i = 0; i < all.length; i++) {
            if (maxPrice <= 0 || ((SecondHandPost) all[i]).getPrice() <= maxPrice) {
                n++;
            }
        }
        Post[] result = new Post[n];
        int k = 0;
        for (int i = 0; i < all.length; i++) {
            if (maxPrice <= 0 || ((SecondHandPost) all[i]).getPrice() <= maxPrice) {
                result[k] = all[i];
                k++;
            }
        }
        sortByPrice(result);
        return result;
    }

    public Post[] getPostsByOwner(String ownerId) {
        int n = 0;
        for (int i = 0; i < postCount; i++) {
            if (posts[i].isOwnedBy(ownerId)) {
                n++;
            }
        }
        Post[] result = new Post[n];
        int k = 0;
        for (int i = 0; i < postCount; i++) {
            if (posts[i].isOwnedBy(ownerId)) {
                result[k] = posts[i];
                k++;
            }
        }
        return result;
    }

    // ---------- sorting (bubble sort by hand, no Arrays.sort) ----------

    /** Bubble sort by date and ID, newest first. */
    private void sortNewestFirst(Post[] arr) {
        for (int i = 0; i < arr.length - 1; i++) {
            for (int j = 0; j < arr.length - 1 - i; j++) {
                String a = arr[j].getCreatedDate() + arr[j].getId();
                String b = arr[j + 1].getCreatedDate() + arr[j + 1].getId();
                if (a.compareTo(b) < 0) {
                    Post tmp = arr[j];
                    arr[j] = arr[j + 1];
                    arr[j + 1] = tmp;
                }
            }
        }
    }

    /** Bubble sort by price, cheapest first. */
    private void sortByPrice(Post[] arr) {
        for (int i = 0; i < arr.length - 1; i++) {
            for (int j = 0; j < arr.length - 1 - i; j++) {
                if (((SecondHandPost) arr[j]).getPrice() > ((SecondHandPost) arr[j + 1]).getPrice()) {
                    Post tmp = arr[j];
                    arr[j] = arr[j + 1];
                    arr[j + 1] = tmp;
                }
            }
        }
    }

    // ---------- edit / close / delete (business rules) ----------

    /** Only the poster can edit. */
    public void editPost(User user, String id, String group, String newTitle, String newDescription)
            throws NotFoundException, UnauthorizedException, InvalidInputException, exception.SaveFailedException {
        Post p = findInGroup(id, group);
        if (!p.isOwnedBy(user.getId())) {
            throw new UnauthorizedException("You can only edit your own posts.");
        }
        p.setTitle(TextUtil.requireText("Title", newTitle, 60));
        p.setDescription(TextUtil.optionalText("Description", newDescription, 300));
        save();
    }

    /** The seller changes the price (it must be above 0). */
    public void editPrice(User user, String id, double newPrice)
            throws NotFoundException, UnauthorizedException, InvalidInputException, exception.SaveFailedException {
        SecondHandPost p = (SecondHandPost) findInGroup(id, "SALE");
        if (!p.isOwnedBy(user.getId())) {
            throw new UnauthorizedException("You can only edit your own posts.");
        }
        if (!Double.isFinite(newPrice) || newPrice <= 0 || newPrice > 100000) {
            throw new InvalidInputException("Price must be more than RM 0 and at most RM 100000.");
        }
        p.setPrice(newPrice);
        save();
    }

    /** Close = team CLOSED / item RETURNED / item SOLD. Only the poster can do it. */
    public void closePost(User user, String id, String group)
            throws NotFoundException, UnauthorizedException, InvalidInputException, exception.SaveFailedException {
        Post p = findInGroup(id, group);
        if (!p.isOwnedBy(user.getId())) {
            throw new UnauthorizedException("Only the person who posted this can change its status.");
        }
        if (!p.isOpen()) {
            throw new InvalidInputException("This post is already " + p.getStatus() + ".");
        }
        p.close();                                   // polymorphism: each subclass sets its own status
        save();
    }

    /** The poster or an Admin can delete. Shifts the array left. Returns the removed post. */
    public Post deletePost(User user, String id, String group)
            throws NotFoundException, UnauthorizedException, InvalidInputException, exception.SaveFailedException {
        Post p = findInGroup(id, group);
        if (!p.isOwnedBy(user.getId()) && !user.canManageAllPosts()) {
            throw new UnauthorizedException("Only the person who posted this (or the Admin) can delete it.");
        }
        int idx = indexOf(p.getId());
        for (int i = idx; i < postCount - 1; i++) {
            posts[i] = posts[i + 1];
        }
        posts[postCount - 1] = null;
        postCount--;
        save();
        return p;
    }

    // ---------- counts for dashboard / report ----------

    /** Number of posts of one kind. */
    public int countByType(String type, boolean onlyOpen) {
        int n = 0;
        for (int i = 0; i < postCount; i++) {
            if (posts[i].getType().equals(type) && (!onlyOpen || posts[i].isOpen())) {
                n++;
            }
        }
        return n;
    }

    public int getCount() {
        return postCount;
    }
}
