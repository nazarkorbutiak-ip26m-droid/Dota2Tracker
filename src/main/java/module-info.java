module com.example.fxdotatracker {

    requires javafx.controls;
    requires javafx.fxml;
    requires javafx.web;

    requires jdk.httpserver;

    requires org.controlsfx.controls;
    requires com.dlsc.formsfx;
    requires net.synedra.validatorfx;
    requires org.kordamp.ikonli.javafx;
    requires org.kordamp.bootstrapfx.core;
    requires eu.hansolo.tilesfx;
    requires com.almasb.fxgl.all;
    requires annotations;

    opens com.example.fxdotatracker to javafx.fxml;
    exports com.example.fxdotatracker;
    exports com.example.fxdotatracker.Controllers;
    opens com.example.fxdotatracker.Controllers to javafx.fxml;
}