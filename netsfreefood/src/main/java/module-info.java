module com.example.upennfreefood {
    requires javafx.controls;
    requires javafx.fxml;


    opens com.example.upennfreefood to javafx.fxml;
    exports com.example.upennfreefood;
}