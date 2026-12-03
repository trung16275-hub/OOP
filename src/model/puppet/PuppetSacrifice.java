package model.puppet;

import java.util.List;

public enum PuppetSacrifice {
    EYES("When the lights go out and something stands beside you, what will you wish you still had?",
            List.of("Hearing", "Vision", "Strength", "Memory"), 1, "YOU CAN STILL SEE.\nBUT YOU CANNOT LOOK BACK.\nREMEMBER WHAT YOU HAVE LOST."),
    HANDS("When I pull your strings, your hands move without your permission. What must you do?",
            List.of("Fight", "Escape", "Obey", "Hide"), 2, "GOOD PUPPET."),
    LEGS("You hear footsteps behind you. You try to run, but your legs are broken. What keeps you from escaping?",
            List.of("Darkness", "Fear", "Silence", "Injury"), 3, "THEY ARE GETTING CLOSER."),
    MIND("You close your eyes and see another version of yourself. You wake up, but it is still there. What did you think it was?",
            List.of("Memory", "Dream", "Shadow", "Reflection"), 1, "YOU NEVER WOKE UP.");

    public static final List<PuppetSacrifice> ORDER = List.of(values());
    public static final List<String> NUMERALS = List.of("I", "II", "III", "IV");
    private final String question;
    private final List<String> options;
    private final int answer;
    private final String message;

    PuppetSacrifice(String question, List<String> options, int answer, String message) {
        this.question = question;
        this.options = options;
        this.answer = answer;
        this.message = message;
    }

    public String question() { return question; }
    public List<String> options() { return options; }
    public boolean matches(int choice) { return choice == answer; }
    String answer() { return options.get(answer); }
    public char letter() { return answer().charAt(0); }
    public String message() { return message; }
}
