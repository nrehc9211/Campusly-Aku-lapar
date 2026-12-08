package api;

import app.ServiceHub;
import exception.CampuslyException;
import exception.InvalidInputException;
import model.Post;
import model.Student;
import model.User;

/**
 * /api/lost/... and /api/market/...  (one class, two groups: LOSTFOUND or SALE)
 * List/search, details, create (with photo), edit, mark returned / sold, delete, contact poster.
 */
public class PostApi extends ApiHandler {
    private final String group;     // "LOSTFOUND" or "SALE"

    public PostApi(ServiceHub hub, String group) {
        super(hub);
        this.group = group;
    }

    @Override
    public String handle(String action, ApiRequest r) throws CampuslyException {
        switch (action) {
            case "list": {
                User u = needUser(r);
                Post[] list;
                if (r.get("mine").equals("true")) {
                    list = mineOnly(hub.posts.getPostsByOwner(u.getId()));
                } else if (group.equals("LOSTFOUND")) {
                    list = hub.posts.searchLostFound(r.get("q"), r.get("location"), r.get("status"));
                    list = kindOnly(list, r.get("kind"));
                } else {
                    double max = r.get("maxPrice").isEmpty() ? 0 : r.getDouble("maxPrice", "Max price");
                    list = categoryOnly(hub.posts.searchMarket(r.get("q"), max), r.get("category"));
                }
                return okJson().putRaw("posts", postsJson(list, u)).toString();
            }
            case "detail": {
                User u = needUser(r);
                Post p = inGroup(hub.posts.findById(r.get("id")));
                return okJson().putRaw("post", postJson(p, u)).toString();
            }
            case "create": {
                Student s = needStudent(r);
                Post p;
                if (group.equals("LOSTFOUND")) {
                    p = hub.posts.createLostFoundPost(s, r.get("kind"), r.get("title"), r.get("category"),
                        r.get("location"), r.get("dateFound"), r.get("description"));
                } else {
                    p = hub.posts.createSalePost(s, r.get("title"), r.get("description"), r.getDouble("price", "Price"),
                        r.get("condition"), r.get("category"), r.get("pickupLocation"));
                }
                try {
                    String file = hub.photos.savePhoto(p.getId(), r.get("photo"));
                    if (!file.isEmpty()) {
                        hub.posts.setPhoto(p, file);
                    }
                } catch (InvalidInputException e) {
                    hub.deletePost(s, p.getId(), group);          // a bad photo: undo the post, show the error
                    throw e;
                }
                return okJson().put("id", p.getId()).toString();
            }
            case "edit": {
                User u = needStudent(r);
                // Validate the price BEFORE anything is saved, so a bad price
                // cannot leave a half-edited post (title saved, price not).
                if (group.equals("SALE") && !r.get("price").isEmpty()) {
                    double price = r.getDouble("price", "Price");
                    if (!Double.isFinite(price) || price <= 0 || price > 100000) {
                        throw new InvalidInputException("Price must be more than RM 0 and at most RM 100000.");
                    }
                }
                hub.posts.editPost(u, r.get("id"), group, r.get("title"), r.get("description"));
                if (group.equals("SALE") && !r.get("price").isEmpty()) {
                    hub.posts.editPrice(u, r.get("id"), r.getDouble("price", "Price"));
                }
                return ok();
            }
            case "close": {
                hub.posts.closePost(needStudent(r), r.get("id"), group);
                return ok();
            }
            case "delete": {
                hub.deletePost(needUser(r), r.get("id"), group);
                return ok();
            }
            case "contact": {
                User poster = hub.getPosterContact(needUser(r), r.get("id"), group);
                return okJson().put("name", poster.getDisplayName()).put("email", poster.getEmail()).toString();
            }
            default:
                return null;
        }
    }

    /** Stops a post of another page from being opened here. */
    private Post inGroup(Post p) throws InvalidInputException {
        boolean lf = p.getType().equals("LOST") || p.getType().equals("FOUND");
        if (group.equals("LOSTFOUND") != lf) {
            throw new InvalidInputException("Post " + p.getId() + " is not on this page.");
        }
        return p;
    }

    /** Keeps only the posts that belong to this page. */
    private Post[] mineOnly(Post[] mine) {
        Post[] tmp = new Post[mine.length];
        int n = 0;
        for (int i = 0; i < mine.length; i++) {
            boolean lf = mine[i].getType().equals("LOST") || mine[i].getType().equals("FOUND");
            if ((group.equals("LOSTFOUND") && lf) || (group.equals("SALE") && mine[i].getType().equals("SALE"))) {
                tmp[n] = mine[i];
                n++;
            }
        }
        return trim(tmp, n);
    }

    /** Keeps only LOST or only FOUND posts. */
    private static Post[] kindOnly(Post[] list, String kind) {
        if (kind.isEmpty() || kind.equals("ALL")) {
            return list;
        }
        Post[] tmp = new Post[list.length];
        int n = 0;
        for (int i = 0; i < list.length; i++) {
            if (list[i].getType().equals(kind)) {
                tmp[n] = list[i];
                n++;
            }
        }
        return trim(tmp, n);
    }

    /** Keeps only items of one category. */
    private static Post[] categoryOnly(Post[] list, String category) {
        if (category.isEmpty() || category.equals("All")) {
            return list;
        }
        Post[] tmp = new Post[list.length];
        int n = 0;
        for (int i = 0; i < list.length; i++) {
            if (((model.SecondHandPost) list[i]).getCategory().equalsIgnoreCase(category)) {
                tmp[n] = list[i];
                n++;
            }
        }
        return trim(tmp, n);
    }

    /** Copies the first n elements into an array of exactly that size. */
    private static Post[] trim(Post[] tmp, int n) {
        Post[] out = new Post[n];
        for (int i = 0; i < n; i++) {
            out[i] = tmp[i];
        }
        return out;
    }
}
