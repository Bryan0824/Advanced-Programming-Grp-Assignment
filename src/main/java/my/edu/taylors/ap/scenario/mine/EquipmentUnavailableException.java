package my.edu.taylors.ap.scenario.mine;

import my.edu.taylors.ap.scenario.common.RuleViolationException;

public class EquipmentUnavailableException extends RuleViolationException {
    public EquipmentUnavailableException(String equipmentCode) {
        super("STOCK", "Equipment " + equipmentCode + " currently has no available units.");
    }
}