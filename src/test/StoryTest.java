package test;

import story.CutsceneLine;
import story.CutscenePlayer;
import story.CutsceneScript;

import java.io.IOException;
import java.io.StringReader;
import java.util.List;

public class StoryTest {
    public static void main(String[] args) throws IOException {
        System.out.println("--- Story / Cutscene Tests ---");
        testScriptParsingDirectivesAndPersistence();
        testChoiceLabelAndEndingFlow();
        testPrologueAndEpilogueScriptsLoadCleanly();
        testTypewriterAndAdvanceFlow();
        testSkipAndEmptyScript();
        System.out.println("All StoryTest checks passed!");
    }

    private static void testScriptParsingDirectivesAndPersistence() throws IOException {
        String raw = """
                \uFEFF# Comment line
                @bg /story/bg/bg_apartment_living.png
                @portrait none
                @speaker none
                Line one.
                Line one continued.

                @portrait /story/portraits/hust_tired.png
                @speaker HUST GUY
                Line two.
                ---
                @speaker none
                Line three.
                """;
        List<CutsceneLine> lines = CutsceneScript.parse(new StringReader(raw));
        assert lines.size() == 3 : "Expected 3 slides, got " + lines.size();

        CutsceneLine first = lines.get(0);
        assert first.speaker() == null : "First slide speaker should be null";
        assert first.portraitPath() == null : "First slide portrait should be null";
        assert "/story/bg/bg_apartment_living.png".equals(first.backgroundPath());
        assert "Line one.\nLine one continued.".equals(first.text());

        CutsceneLine second = lines.get(1);
        assert "HUST GUY".equals(second.speaker());
        assert "/story/portraits/hust_tired.png".equals(second.portraitPath());
        assert "/story/bg/bg_apartment_living.png".equals(second.backgroundPath())
                : "Background should persist across slides";

        CutsceneLine third = lines.get(2);
        assert third.speaker() == null : "Speaker should reset on '@speaker none'";
        assert "/story/portraits/hust_tired.png".equals(third.portraitPath())
                : "Portrait should persist until changed";
        System.out.println("✓ testScriptParsingDirectivesAndPersistence: OK");
    }

    private static void testChoiceLabelAndEndingFlow() throws IOException {
        String raw = """
                @label start
                Pick one.
                @choice Jump -> path_jump
                @choice Police -> path_police

                @label path_police
                Bad ending.
                @choice Rewind -> path_jump
                @choice Menu -> @end:menu

                @label path_jump
                Into the Backrooms!
                @end start
                """;
        List<CutsceneLine> lines = CutsceneScript.parse(new StringReader(raw));
        assert lines.size() == 3 : "Expected 3 slides";
        assert lines.get(0).hasChoices() && lines.get(0).choices().size() == 2;

        // Branch 1: pick Police -> then pick Menu
        CutscenePlayer playerMenu = new CutscenePlayer(lines);
        assert playerMenu.isBranching();
        assert !playerMenu.isChoicePromptVisible() : "Choices should wait until typewriter finishes";
        playerMenu.advance(); // snaps text
        assert playerMenu.isChoicePromptVisible();
        playerMenu.moveChoiceSelection(1);
        assert playerMenu.getSelectedChoiceIndex() == 1;
        playerMenu.advance(); // confirms "Police"
        assert "path_police".equals(playerMenu.getCurrentLine().id());
        playerMenu.advance(); // snaps "Bad ending."
        playerMenu.moveChoiceSelection(1); // "Menu"
        playerMenu.advance(); // finishes with "menu"
        assert playerMenu.isFinished();
        assert "menu".equals(playerMenu.getOutcome()) : "Expected 'menu', got " + playerMenu.getOutcome();

        // Branch 2: pick Police -> then pick Rewind -> finish with "start"
        CutscenePlayer playerRewind = new CutscenePlayer(lines);
        playerRewind.advance(); // snaps
        playerRewind.choose(1); // Police
        playerRewind.advance(); // snaps "Bad ending."
        playerRewind.choose(0); // Rewind -> path_jump
        assert "path_jump".equals(playerRewind.getCurrentLine().id());
        playerRewind.advance(); // snaps
        playerRewind.advance(); // ends with "start"
        assert playerRewind.isFinished();
        assert "start".equals(playerRewind.getOutcome());
        System.out.println("✓ testChoiceLabelAndEndingFlow: OK");
    }

    private static void testPrologueAndEpilogueScriptsLoadCleanly() {
        List<CutsceneLine> prologue = CutsceneScript.load("/story/prologue.txt");
        assert prologue.size() >= 20 : "Prologue should contain full apartment + Ending 0 + Act I slides";
        boolean hasRiftChoice = prologue.stream().anyMatch(l -> "rift_choice".equals(l.id()) && l.choices().size() == 2);
        boolean hasEnding0 = prologue.stream().anyMatch(l -> "call_police".equals(l.id()));
        boolean hasJumpIn = prologue.stream().anyMatch(l -> "jump_in".equals(l.id()));
        assert hasRiftChoice : "Prologue should contain rift_choice with 2 choices";
        assert hasEnding0 : "Prologue should contain call_police Ending 0 branch";
        assert hasJumpIn : "Prologue should contain jump_in Act I branch";

        List<CutsceneLine> epilogue = CutsceneScript.load("/story/epilogue.txt");
        assert epilogue.size() >= 8 : "Epilogue should contain rescue + apartment + deadline slides";
        for (CutsceneLine line : epilogue) {
            assert line.text() != null && !line.text().isBlank() : "Epilogue slide text should not be blank";
        }
        System.out.println("✓ testPrologueAndEpilogueScriptsLoadCleanly: OK (prologue="
                + prologue.size() + ", epilogue=" + epilogue.size() + ")");
    }

    private static void testTypewriterAndAdvanceFlow() {
        List<CutsceneLine> slides = List.of(
                new CutsceneLine("A", null, null, "Hello world"),
                new CutsceneLine("B", null, null, "End")
        );
        CutscenePlayer player = new CutscenePlayer(slides, 10.0);

        assert !player.isFinished();
        assert "".equals(player.getVisibleText());
        assert !player.isLineFullyRevealed();

        player.update(0.5); // 5 chars
        assert "Hello".equals(player.getVisibleText()) : "Got: " + player.getVisibleText();
        assert !player.isLineFullyRevealed();

        // First advance while typing snaps to full line without advancing slide index
        player.advance();
        assert player.isLineFullyRevealed();
        assert "Hello world".equals(player.getVisibleText());
        assert player.getCurrentIndex() == 0;

        // Second advance moves to next slide
        player.advance();
        assert player.getCurrentIndex() == 1;
        assert "".equals(player.getVisibleText());

        // Snap and finish
        player.advance();
        assert "End".equals(player.getVisibleText());
        player.advance();
        assert player.isFinished();
        assert CutscenePlayer.DEFAULT_OUTCOME.equals(player.getOutcome());
        System.out.println("✓ testTypewriterAndAdvanceFlow: OK");
    }

    private static void testSkipAndEmptyScript() {
        CutscenePlayer empty = new CutscenePlayer(List.of());
        assert empty.isFinished();
        assert "".equals(empty.getVisibleText());

        CutscenePlayer active = new CutscenePlayer(List.of(
                new CutsceneLine(null, null, null, "One"),
                new CutsceneLine(null, null, null, "Two")
        ));
        active.skip();
        assert active.isFinished();
        assert CutscenePlayer.DEFAULT_OUTCOME.equals(active.getOutcome());
        System.out.println("✓ testSkipAndEmptyScript: OK");
    }
}
