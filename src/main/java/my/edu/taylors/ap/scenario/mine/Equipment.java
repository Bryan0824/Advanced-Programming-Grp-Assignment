package my.edu.taylors.ap.scenario.mine;

public record Equipment(
        String code,
        String name,
        String category,
        int quantity
) {
    public boolean requiresSafetyQuiz() {
        return "SOLDERING".equalsIgnoreCase(category) || "LASER".equalsIgnoreCase(category);
    }

    public boolean isPrinter3d() {
        return "PRINTER3D".equalsIgnoreCase(category);
    }
}