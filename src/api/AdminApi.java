package api;

import ai.AILogger;
import app.ServiceHub;
import exception.CampuslyException;
import model.Admin;
import model.FaqEntry;
import model.Post;
import model.Ticket;
import model.User;
import util.JsonBuilder;

/**
 * /api/admin/...  Every action checks the user is the Admin (needAdmin) and the managers
 * check it again, so a student cannot use these even by typing the URL.
 */
public class AdminApi extends ApiHandler {

    public AdminApi(ServiceHub hub) {
        super(hub);
    }

    @Override
    public String handle(String action, ApiRequest r) throws CampuslyException {
        Admin a = needAdmin(r);
        switch (action) {
            case "overview": {
                return okJson().put("students", hub.users.countByRole("STUDENT"))
                    .put("openTeams", hub.posts.countByType("TEAM", true))
                    .put("lostOpen", hub.posts.countByType("LOST", true) + hub.posts.countByType("FOUND", true))
                    .put("forSale", hub.posts.countByType("SALE", true))
                    .put("pendingRequests", hub.teams.countPending())
                    .put("classes", hub.courses.getClassCount())
                    .put("unverified", hub.events.countUnverified())
                    .put("openTickets", hub.tickets.countOpen()).put("aiToday", AILogger.countToday(null)).put("aiTotal", AILogger.countAll()).toString();
            }
            case "posts": {
                String type = r.get("type");
                Post[] all = hub.posts.search(type.isEmpty() || type.equals("ALL") ? "ALL" : type, r.get("q"));
                return okJson().putRaw("posts", postsJson(all, a)).toString();
            }
            case "deletepost": {
                hub.deletePost(a, r.get("id"), "ALL");
                return ok();
            }
            case "users": {
                User[] all = hub.users.getAllUsers(a);
                String[] items = new String[all.length];
                for (int i = 0; i < all.length; i++) {
                    items[i] = new JsonBuilder().put("id", all[i].getId()).put("studentId", all[i].getStudentId())
                        .put("name", all[i].getDisplayName()).put("email", all[i].getEmail()).put("role", all[i].getRole())
                        .put("faculty", all[i].getFaculty()).put("locked", hub.users.isLocked(all[i])).toString();
                }
                return okJson().putRaw("users", JsonBuilder.array(items, items.length)).toString();
            }
            case "deleteuser": {
                hub.users.deleteUser(a, r.get("id"));
                hub.tickets.removeFor(r.get("id").trim().toUpperCase());
                hub.google.removeAll(r.get("id").trim().toUpperCase());
                hub.apiKeys.remove(r.get("id").trim().toUpperCase());   // the ID may be used again later
                return ok();
            }
            case "unlock": {
                hub.users.unlock(a, r.get("id"));
                return ok();
            }
            case "faq": {
                FaqEntry[] list = hub.faq.getAll();
                String[] items = new String[list.length];
                for (int i = 0; i < list.length; i++) {
                    items[i] = list[i].toJson();
                }
                return okJson().putRaw("entries", JsonBuilder.array(items, items.length)).put("guideCount", hub.faq.getGuideCount()).toString();
            }
            case "guide": {          // look something up in the built-in questions
                FaqEntry[] list = hub.faq.search(r.get("q"), 12);
                String[] items = new String[list.length];
                int n = 0;
                for (int i = 0; i < list.length; i++) {
                    if (list[i] instanceof model.GuideEntry) {
                        items[n] = list[i].toJson();
                        n++;
                    }
                }
                return okJson().putRaw("entries", JsonBuilder.array(items, n)).toString();
            }
            case "tickets": {
                Ticket[] list = hub.tickets.getAll(a);
                String[] items = new String[list.length];
                for (int i = 0; i < list.length; i++) {
                    String name = list[i].getUserId();
                    try {
                        name = hub.users.findById(name).getDisplayName();
                    } catch (exception.NotFoundException e) {
                        name = "(deleted account)";
                    }
                    items[i] = list[i].toJson(name);
                }
                return okJson().putRaw("tickets", JsonBuilder.array(items, items.length)).toString();
            }
            case "messages": {
                model.ContactMessage[] list = hub.contact.getAll(a);
                String[] items = new String[list.length];
                for (int i = 0; i < list.length; i++) {
                    items[i] = list[i].toJson();
                }
                return okJson().putRaw("messages", JsonBuilder.array(items, items.length)).toString();
            }
            case "donemessage": {
                hub.contact.markDone(a, r.get("id"));
                return ok();
            }
            case "deletemessage": {
                hub.contact.delete(a, r.get("id"));
                return ok();
            }
            case "answerticket": {   // with keywords, the answer is also added to the Campus FAQ
                if (!r.get("keywords").trim().isEmpty()) {
                    hub.faq.add(a, r.get("keywords"), r.get("answer"));
                }
                hub.tickets.answer(a, r.get("id"), r.get("answer"));
                return ok();
            }
            case "deleteticket": {
                hub.tickets.delete(a, r.get("id"));
                return ok();
            }
            case "addfaq": {
                hub.faq.add(a, r.get("keywords"), r.get("answer"));
                return ok();
            }
            case "deletefaq": {
                hub.faq.delete(a, r.getInt("number", "Entry number"));
                return ok();
            }
            case "events": {
                return okJson().putRaw("events", TeamApi.eventsJson(hub.events.getAll())).toString();
            }
            case "verifyevent": {
                hub.events.verify(a, r.get("id"));
                return ok();
            }
            case "editevent": {
                hub.events.edit(a, r.get("id"), r.get("name"), r.get("date"), r.get("organiser"), r.get("details"), r.get("link"));
                return ok();
            }
            case "deleteevent": {
                hub.events.delete(a, r.get("id"));
                return ok();
            }
            case "report": {
                return okJson().put("report", hub.reports.generate(a)).toString();
            }
            case "ailog": {
                return okJson().putList("lines", AILogger.readLog(a)).toString();
            }
            default:
                return null;
        }
    }
}
