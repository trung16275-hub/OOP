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
        testPrologueScriptLoadsCleanly();
        testTypewriterAndAdvanceFlow();
        testSkipAndEmptyScript();
        System.out.println("All StoryTest checks passed!");
    }

    private static void testScriptParsingDirectivesAndPersistence() throws IOException {
        String raw = """
                \uFEFF# Comment line
                @bg /introoutro/game_intro_panel.png
                @portrait none
                @speaker none
                Line one.
                Line one continued.

                @portrait /player/ak47/idle_0.png
                @speaker HAZMAT-07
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
        assert "/introoutro/game_intro_panel.png".equals(first.backgroundPath());
        assert "Line one.\nLine one continued.".equals(first.text());

        CutsceneLine second = lines.get(1);
        assert "HAZMAT-07".equals(second.speaker());
        assert "/player/ak47/idle_0.png".equals(second.portraitPath());
        assert "/introoutro/game_intro_panel.png".equals(second.backgroundPath())
                : "Background should persist across slides";

        CutsceneLine third = lines.get(2);
        assert third.speaker() == null : "Speaker should reset on '@speaker none'";
        assert "/player/ak47/idle_0.png".equals(third.portraitPath())
                : "Portrait should persist until changed";
        System.out.println("✓ testScriptParsingDirectivesAndPersistence: OK");
    }

    private static void testPrologueScriptLoadsCleanly() {
        List<CutsceneLine> lines = CutsceneScript.load("/story/prologue.txt");
        assert !lines.isEmpty() : "Prologue script should load at least one slide";
        for (CutsceneLine line : lines) {
            assert line.text() != null && !line.text().isBlank() : "Slide text should not be blank";
        }
        System.out.println("✓ testPrologueScriptLoadsCleanly: OK (" + lines.size() + " slides)");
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
        System.out.println("✓ testSkipAndEmptyScript: OK");
    }
}
