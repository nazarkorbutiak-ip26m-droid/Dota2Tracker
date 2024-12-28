package com.example.fxdotatracker.Controllers;

import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.text.TextFlow;

public class RatingStatisticController {
    @FXML
    private TextField NicknameTextField, StartRatingTextField, GameNumberTextField, HeroTextField, RatingTextField;

    @FXML
    private Button AddButton, ResultButton;

    @FXML
    private CheckBox CarryPossitionCheckBox, MidPossitionCheckBox, HardPossitionCheckBox, SupportPossitionCheckBox, FullSupportPossitionCheckBox;

    @FXML
    private RadioButton VictoryRadioButton;

    @FXML
    private TextFlow ResultsTextFlow;

    @FXML
    private void onAddButtonClick() {


        System.out.println("Button clicked!");
    }

    @FXML
    private void onResultButtonClick() {
        System.out.println("Button clicked!");
    }
}