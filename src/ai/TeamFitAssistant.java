package ai;

import exception.AILimitExceededException;
import exception.AIServiceException;
import exception.InvalidInputException;
import exception.NotFoundException;
import manager.TeamManager;
import model.AIResult;
import model.Student;
import model.TeamFit;

/**
 * Teammate fit assistant: Java calculates the fit (TeamManager.calculateFit),
 * the AI only explains those numbers in friendly words.
 * If the AI is unavailable, the Java explanation is shown.
 */
public class TeamFitAssistant {
    private final TeamManager teams;
    private final AIHelper ai;
    private final PromptGuard guard;

    public TeamFitAssistant(TeamManager teams, AIHelper ai, PromptGuard guard) {
        this.teams = teams;
        this.ai = ai;
        this.guard = guard;
    }

    /**
     * "Find my fit": Java ranks the open teams (TeamManager.recommend); the AI writes
     * one sentence per team. Without AI, Java's own numbers are shown.
     */
    public AIResult recommend(Student s, TeamFit[] top)
            throws exception.NoInfoFoundException, AILimitExceededException, exception.SaveFailedException {
        if (top.length == 0) {
            throw new exception.NoInfoFoundException("There are no open teams to recommend right now.");
        }
        guard.checkDailyLimit(s);
        String facts = "";
        for (int i = 0; i < top.length; i++) {
            facts += (i + 1) + ". " + top[i].toText().replace("\n", "; ") + "\n";
        }
        String prompt = PromptGuard.SYSTEM_PREFIX
            + "For each team below write exactly one short sentence (start with the team name and a colon) "
            + "telling the student why it could fit. Use ONLY these facts and do not change any number:\n" + facts;
        try {
            String reply = ai.ask(prompt, s.getId());
            AILogger.log(s.getId(), "TEAM_FIT", reply);
            return new AIResult(reply, true, null);
        } catch (AIServiceException e) {
            return new AIResult(facts, false, "AI is unavailable (" + e.getMessage() + ") \u2013 showing Java's calculation only.");
        }
    }

    /** Explains how well the student fits one team, using only the numbers Java calculated. */
    public AIResult explain(Student s, String teamId)
            throws NotFoundException, InvalidInputException, AILimitExceededException, exception.SaveFailedException {
        TeamFit fit = teams.calculateFit(s, teamId);
        guard.checkDailyLimit(s);
        String prompt = PromptGuard.SYSTEM_PREFIX
            + "In 2-3 sentences, tell the student how well they fit this team, using ONLY these facts "
            + "(do not change any number):\n" + fit.toText();
        try {
            String reply = ai.ask(prompt, s.getId());
            AILogger.log(s.getId(), "TEAM_FIT", reply);
            return new AIResult(fit.toText() + "\n\n" + reply, true, null);
        } catch (AIServiceException e) {
            return new AIResult(fit.toText(), false, "AI is unavailable (" + e.getMessage() + ") - showing Java's calculation only.");
        }
    }
}
