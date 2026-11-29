package my.edu.taylors.ap.scenario.mine;

import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import my.edu.taylors.ap.data.DataAccessException;

import java.util.List;

/**
 * LangChain4j tool for searching Makerspace equipment and live availability.
 */
public class EquipmentTools {

    private final MakerspaceService service;

    public EquipmentTools(MakerspaceService service) {
        this.service = service;
    }

    @Tool("Search Makerspace equipment by code, name, or category (or 'all' to list everything), showing live stock and M1 safety quiz requirement.")
    public String searchEquipment(@P("Equipment code, keyword, category (e.g. SOLDERING, LASER, PRINTER3D), or 'all'") String queryOrCategory)
            throws DataAccessException {
        List<MakerspaceService.EquipmentAvailability> matches = service.searchEquipment(queryOrCategory);
        if (matches.isEmpty()) {
            return "No equipment found matching: " + queryOrCategory;
        }
        StringBuilder sb = new StringBuilder();
        for (MakerspaceService.EquipmentAvailability entry : matches) {
            Equipment eq = entry.equipment();
            sb.append(eq.code())
                    .append(" | ").append(eq.name())
                    .append(" | Category: ").append(eq.category())
                    .append(" | Available: ").append(entry.availableUnits()).append("/").append(eq.quantity())
                    .append(" | Safety Quiz Required: ").append(eq.requiresSafetyQuiz() ? "Yes (M1)" : "No")
                    .append("\n");
        }
        return sb.toString().trim();
    }
}