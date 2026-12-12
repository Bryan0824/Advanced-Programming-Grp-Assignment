package my.edu.taylors.ap.ui;

import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import my.edu.taylors.ap.scenario.mine.MakerspaceService;

/**
 * Live "Makerspace" tab: equipment catalog with availability, and the selected member's active loans.
 * Pure JavaFX, no business logic: all data comes from {@link MakerspaceService}.
 */
public class MakerspaceTab {

    public record CatalogRow(String code, String name, String category, String status) {}

    public record LoanRow(String loanId, String equipmentCode, String dueAt) {}

    private final MakerspaceService service;
    private final ConversationModel model;

    private final ObservableList<CatalogRow> catalogRows = FXCollections.observableArrayList();
    private final ObservableList<LoanRow> loanRows = FXCollections.observableArrayList();
    private final Label loansTitle = new Label("Active loans");
    private final Label message = new Label();

    public MakerspaceTab(MakerspaceService service, ConversationModel model) {
        this.service = service;
        this.model = model;
        // reload whenever the selected member changes
        model.userIdProperty().addListener((obs, oldId, newId) -> refresh());
    }

    public VBox build() {
        TableView<CatalogRow> catalog = new TableView<>(catalogRows);
        catalog.getColumns().add(column("Equipment ID", 100, CatalogRow::code));
        catalog.getColumns().add(column("Name", 220, CatalogRow::name));
        catalog.getColumns().add(column("Category", 100, CatalogRow::category));
        catalog.getColumns().add(column("Status / Available", 130, CatalogRow::status));
        catalog.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);

        TableView<LoanRow> loans = new TableView<>(loanRows);
        loans.getColumns().add(column("Loan ID", 90, LoanRow::loanId));
        loans.getColumns().add(column("Equipment ID", 110, LoanRow::equipmentCode));
        loans.getColumns().add(column("Due At", 150, LoanRow::dueAt));
        loans.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);

        Button reload = new Button("Refresh");
        reload.setOnAction(e -> refresh());

        Label catalogTitle = new Label("Equipment catalog");
        catalogTitle.setStyle("-fx-font-weight: bold;");
        loansTitle.setStyle("-fx-font-weight: bold;");
        message.setStyle("-fx-text-fill: #b00020;");

        HBox top = new HBox(8, catalogTitle, reload);
        VBox box = new VBox(6, top, catalog, loansTitle, loans, message);
        box.setPadding(new Insets(8));
        VBox.setVgrow(catalog, Priority.ALWAYS);
        VBox.setVgrow(loans, Priority.ALWAYS);

        refresh();
        return box;
    }

    /** Reloads both tables from the service. Safe to call at any time. */
    public void refresh() {
        try {
            catalogRows.setAll(service.searchEquipment("").stream()
                    .map(a -> new CatalogRow(
                            a.equipment().code(),
                            a.equipment().name(),
                            a.equipment().category(),
                            a.availableUnits() > 0
                                    ? a.availableUnits() + " of " + a.equipment().quantity() + " available"
                                    : "Unavailable"))
                    .toList());

            String id = model.userIdProperty().get();
            loansTitle.setText("Active loans for " + (id == null ? "-" : id));
            if (id == null || id.isBlank()) {
                loanRows.clear();
            } else {
                loanRows.setAll(service.activeLoansFor(id).stream()
                        .map(l -> new LoanRow(l.loanId(), l.equipmentCode(),
                                l.due() == null ? "-" : l.due().replace('T', ' ')))
                        .toList());
            }
            message.setText("");
        } catch (Exception e) {
            loanRows.clear();
            message.setText("Could not load data: " + e.getMessage());
        }
    }

    private static <T> TableColumn<T, String> column(String title, double width,
                                                     java.util.function.Function<T, String> getter) {
        TableColumn<T, String> col = new TableColumn<>(title);
        col.setPrefWidth(width);
        col.setCellValueFactory(c -> new SimpleStringProperty(getter.apply(c.getValue())));
        return col;
    }
}