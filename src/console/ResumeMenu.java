package console;

import app.ServiceHub;
import exception.CampuslyException;
import model.Resume;
import model.Student;
import util.TextUtil;

/** Resume: create, show, check, AI wording, save as txt, delete. The Word file is made on the website. */
public class ResumeMenu extends TextMenu {
    private final Student me;

    public ResumeMenu(ServiceHub hub, Console con, Student me) {
        super(hub, con);
        this.me = me;
    }

    @Override
    public String getTitle() { return "RESUME"; }

    @Override
    public String[] getOptions() {
        return new String[] { "Show my resume", "Create a new resume", "Resume check", "Improve one bullet point (AI)", "Save it to a txt file", "Delete my resume" };
    }

    @Override
    protected void choose(int n) throws CampuslyException {
        switch (n) {
            case 1: con.print(hub.resumes.getResume(me.getId()).toPlainText()); break;
            case 2: create(); break;
            case 3: {
                String[] lines = hub.resumes.getResume(me.getId()).check();
                for (int i = 0; i < lines.length; i++) {
                    lines[i] = lines[i].replace("|", " | ");
                }
                con.printAll(lines, "No problems found.");
                break;
            }
            case 4: show(hub.resumeBuilder.polish(me, con.ask("Bullet point"), con.ask("Role and organisation"))); break;
            case 5: {
                String path = "output/resume_" + me.getId() + ".txt";
                util.FileManager.writeText(path, hub.resumes.getResume(me.getId()).toPlainText());
                con.print("  Saved to " + path);
                break;
            }
            default:
                if (con.confirm("Delete your resume")) {
                    hub.resumes.deleteResume(me);
                    con.print("  Deleted.");
                }
                break;
        }
    }

    /** One education, one experience (optional) and one skill line. More can be added on the website. */
    private void create() throws CampuslyException {
        if (!con.confirm("This replaces your saved resume. Continue")) {
            return;
        }
        String data = TextUtil.join("CONTACT", con.ask("Full name"), me.getEmail(), con.ask("Phone"), con.ask("Location"), "", "");
        data += "\n" + TextUtil.join("EDU", con.ask("University"), con.ask("Degree"), "", con.ask("CGPA (optional)"), con.ask("Start (2024-09)"), con.ask("End (EXPECTED 2028-06)"), "");
        String org = con.ask("Organisation of one experience (Enter = none)");
        if (!org.isEmpty()) {
            data += "\n" + TextUtil.join("EXP", org, con.ask("Role"), "", "", con.ask("Start (2025-01)"), con.ask("End (PRESENT)"), con.ask("What did you achieve?"));
        }
        data += "\n" + TextUtil.join("SKILL", "Skills", con.ask("Skills (comma separated)"));
        Resume r = hub.resumes.saveResume(me, data);
        con.print("  Saved, " + r.getEntryCount() + " parts.");
    }
}
