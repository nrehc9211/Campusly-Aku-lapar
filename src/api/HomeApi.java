package api;

import app.ServiceHub;
import exception.CampuslyException;
import exception.NoInfoFoundException;
import model.AIResult;
import model.Assignment;
import model.ChatMessage;
import model.Post;
import model.Student;
import model.Ticket;
import model.User;
import util.JsonBuilder;

/**
 * /api/home/dashboard and /api/assistant/...
 * The dashboard summary and the campus assistant chat (questions, answers and saved history).
 */
public class HomeApi extends ApiHandler {

    public HomeApi(ServiceHub hub) {
        super(hub);
    }

    @Override
    public String handle(String action, ApiRequest r) throws CampuslyException {
        switch (action) {
            case "dashboard": return dashboard(needStudent(r));
            case "contact": {        // Contact form of the Welcome page, no login needed
                hub.guard.checkBanned("Message", r.get("message"));
                return okJson().put("id", hub.contact.send(r.get("name"), r.get("email"), r.get("topic"), r.get("message")).getId()).toString();
            }
            case "ask": return ask(needUser(r), r.get("q"));
            case "history": {
                ChatMessage[] list = hub.chat.getFor(needUser(r).getId(), 60);
                String[] items = new String[list.length];
                for (int i = 0; i < list.length; i++) {
                    items[i] = list[i].toJson();
                }
                return okJson().putRaw("messages", JsonBuilder.array(items, items.length)).toString();
            }
            case "ticket": {         // a question the assistant could not answer
                User u = needStudent(r);
                hub.guard.checkText("Question", r.get("q"));
                return okJson().put("id", hub.tickets.create(u, r.get("q")).getId()).toString();
            }
            case "tickets": {
                Ticket[] list = hub.tickets.getFor(needUser(r).getId());
                String[] items = new String[list.length];
                for (int i = 0; i < list.length; i++) {
                    items[i] = list[i].toJson("");
                }
                return okJson().putRaw("tickets", JsonBuilder.array(items, items.length)).toString();
            }
            case "clear": {
                hub.chat.clear(needUser(r).getId());
                return ok();
            }
            default:
                return null;
        }
    }

    /**
     * Saves the question, asks the assistant and saves the reply.
     * NoInfoFoundException is caught here so the "I don't have information" reply
     * also appears in the chat history; other exceptions go back to the page.
     */
    private String ask(User u, String q) throws CampuslyException {
        AIResult res;
        try {
            res = hub.assistant.ask(u, q);
        } catch (NoInfoFoundException e) {
            hub.chat.add(u.getId(), "USER", q.trim());
            hub.chat.add(u.getId(), "AI", e.getMessage());
            return okJson().put("reply", e.getMessage()).put("fromAI", false).put("note", (String) null)
                .put("type", "NoInfoFoundException").toString();
        }
        hub.chat.add(u.getId(), "USER", q.trim());
        hub.chat.add(u.getId(), "AI", res.getText(), res.getNote());
        return okJson().put("reply", res.getText()).put("fromAI", res.isFromAI()).put("note", res.getNote()).toString();
    }

    /** Everything the hub page shows for this student. */
    private String dashboard(Student s) {
        Assignment[] soon = hub.courses.getUpcoming(s.getId(), 7);
        String[] si = new String[soon.length];
        for (int i = 0; i < soon.length; i++) {
            si[i] = soon[i].toJson();
        }
        model.Course[] low = hub.courses.getLowAttendance(s.getId());     // attendance below 80%
        String[] li = new String[low.length];
        for (int i = 0; i < low.length; i++) {
            li[i] = low[i].toJson();
        }
        Post[] latest = hub.posts.search("ALL", "");
        Post[] top = new Post[Math.min(4, latest.length)];
        for (int i = 0; i < top.length; i++) {
            top[i] = latest[i];
        }
        model.Event[] ev = hub.events.getUpcoming();
        model.Event[] ev3 = new model.Event[Math.min(3, ev.length)];
        for (int i = 0; i < ev3.length; i++) {
            ev3[i] = ev[i];
        }
        return okJson().putRaw("deadlines", JsonBuilder.array(si, si.length))
            .putRaw("lowAttendance", JsonBuilder.array(li, li.length))
            .putRaw("reminder", new StudyApi(hub).reminderJson(s))            // class starting soon, or null
            .put("classCount", hub.courses.getClassesFor(s.getId()).length)
            .put("pendingRequests", hub.teams.countPendingForHost(s.getId()))
            .put("myPosts", hub.posts.getPostsByOwner(s.getId()).length)
            .put("openTeams", hub.posts.countByType("TEAM", true))
            .put("itemsForSale", hub.posts.countByType("SALE", true))
            .putRaw("events", TeamApi.eventsJson(ev3))
            .putRaw("latest", postsJson(top, s)).toString();
    }
}
