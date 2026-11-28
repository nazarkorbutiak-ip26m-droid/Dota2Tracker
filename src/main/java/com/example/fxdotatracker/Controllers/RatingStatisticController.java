
package com.example.fxdotatracker.Controllers;

import com.sun.net.httpserver.HttpServer;

import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;

import java.io.*;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.Executors;

public class RatingStatisticController {

    @FXML
    private TextField NicknameTextField, StartRatingTextField,
            GameNumberTextField, HeroTextField, RatingTextField;

    @FXML
    private Button AddButton, ResultButton;

    @FXML
    private CheckBox CarryPossitionCheckBox, MidPossitionCheckBox,
            HardPossitionCheckBox, SupportPossitionCheckBox,
            FullSupportPossitionCheckBox;

    @FXML
    private RadioButton VictoryRadioButton, DoubleRadioButton;

    @FXML
    private TextFlow ResultsTextFlow;

    private static final Path DATA_FILE = Paths.get("data", "dota-rating-history.csv");
    private final List<GameRecord> games = new ArrayList<>();
    private ToggleGroup resultGroup;
    private HttpServer metricsServer;
    private double currentRating;
    private double startRating;
    private double totalRatingChange;
    private double lastGameRatingChange;

    private int wins;
    private int doubles;
    private int losses;

    private String currentNickname = "";

    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @FXML
    public void initialize() {
        System.out.println("=== INITIALIZE STARTED ===");

        resultGroup = new ToggleGroup();
        VictoryRadioButton.setToggleGroup(resultGroup);
        DoubleRadioButton.setToggleGroup(resultGroup);

        System.out.println("Radio buttons initialized");

        loadHistory();
        displayHistory();

        System.out.println("Starting Prometheus...");
        startMetricsServer();

        System.out.println("=== INITIALIZE FINISHED ===");
    }

    @FXML
    private void onAddButtonClick() {

        try {
            String nickname = NicknameTextField.getText().trim();
            String hero = HeroTextField.getText().trim();

            if (nickname.isEmpty() || hero.isEmpty()) {
                showError("Заповни нікнейм та героя!");
                return;
            }

            int initialRating = Integer.parseInt(
                    StartRatingTextField.getText().trim());

            int gameNumber = Integer.parseInt(
                    GameNumberTextField.getText().trim());

            int rating = Integer.parseInt(
                    RatingTextField.getText().trim());

            if (initialRating < 0 || rating < 0 || gameNumber < 1) {
                showError("Рейтинг не може бути від'ємним, а номер гри має бути додатним!");
                return;
            }

            // Збір позицій
            List<String> positions = new ArrayList<>();

            if (CarryPossitionCheckBox.isSelected())
                positions.add("Кері");

            if (MidPossitionCheckBox.isSelected())
                positions.add("Мід");

            if (HardPossitionCheckBox.isSelected())
                positions.add("Хард");

            if (SupportPossitionCheckBox.isSelected())
                positions.add("Підтримка");

            if (FullSupportPossitionCheckBox.isSelected())
                positions.add("Повна підтримка");

            if (positions.isEmpty()) {
                showError("Вибери хоча б одну позицію!");
                return;
            }

            if (!games.isEmpty()) {

                GameRecord firstGame = games.get(0);

                if (!firstGame.nickname.equals(nickname)
                        || firstGame.startRating != initialRating) {

                    showError("Для цієї історії нікнейм та початковий рейтинг мають залишатися незмінними!");
                    return;
                }

                for (GameRecord game : games) {
                    if (game.gameNumber == gameNumber) {
                        showError("Гра з таким номером вже існує!");
                        return;
                    }
                }

            } else {
                startRating = initialRating;
                currentNickname = nickname;
            }

            String result;

            if (VictoryRadioButton.isSelected()) {
                result = "Перемога";
            } else if (DoubleRadioButton.isSelected()) {
                result = "Дабл";
            } else {
                result = "Поразка";
            }

            double previousRating = games.isEmpty()
                    ? initialRating
                    : currentRating;

            double ratingChange = rating - previousRating;

            GameRecord game = new GameRecord(
                    nickname,
                    initialRating,
                    gameNumber,
                    hero,
                    rating,
                    result,
                    String.join(", ", positions),
                    ratingChange,
                    LocalDateTime.now().format(DATE_FORMAT)
            );

            games.add(game);
            updateStatistics();
            saveGame(game);
            displayHistory();

            GameNumberTextField.clear();
            HeroTextField.clear();
            RatingTextField.clear();

            resultGroup.selectToggle(null);

            CarryPossitionCheckBox.setSelected(false);
            MidPossitionCheckBox.setSelected(false);
            HardPossitionCheckBox.setSelected(false);
            SupportPossitionCheckBox.setSelected(false);
            FullSupportPossitionCheckBox.setSelected(false);

            showInfo("Результат гри успішно додано!");

        } catch (NumberFormatException e) {
            showError("Початковий рейтинг, номер гри та рейтинг мають бути цілими числами!");
        } catch (IOException e) {
            showError("Помилка запису у файл: " + e.getMessage());
        }
    }

    private void updateStatistics() {

        if (games.isEmpty()) {
            return;
        }

        GameRecord firstGame = games.get(0);
        GameRecord lastGame = games.get(games.size() - 1);

        startRating = firstGame.startRating;
        currentRating = lastGame.rating;

        totalRatingChange = currentRating - startRating;
        lastGameRatingChange = lastGame.ratingChange;

        wins = (int) games.stream()
                .filter(g -> g.result.equals("Перемога"))
                .count();

        doubles = (int) games.stream()
                .filter(g -> g.result.equals("Дабл"))
                .count();

        losses = (int) games.stream()
                .filter(g -> g.result.equals("Поразка"))
                .count();

        currentNickname = lastGame.nickname;
    }

    private void saveGame(GameRecord game) throws IOException {

        Files.createDirectories(DATA_FILE.getParent());

        boolean writeHeader = !Files.exists(DATA_FILE)
                || Files.size(DATA_FILE) == 0;

        try (BufferedWriter writer = Files.newBufferedWriter(
                DATA_FILE,
                StandardCharsets.UTF_8,
                StandardOpenOption.CREATE,
                StandardOpenOption.APPEND)) {

            if (writeHeader) {
                writer.write(
                        "nickname,start_rating,game_number,hero,rating," +
                                "result,positions,rating_change,timestamp"
                );
                writer.newLine();
            }

            writer.write(String.join(",",
                    csv(game.nickname),
                    String.valueOf(game.startRating),
                    String.valueOf(game.gameNumber),
                    csv(game.hero),
                    String.valueOf(game.rating),
                    csv(game.result),
                    csv(game.positions),
                    String.valueOf(game.ratingChange),
                    csv(game.timestamp)
            ));

            writer.newLine();
        }
    }

    private String csv(String value) {
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }

    private void loadHistory() {

        if (!Files.exists(DATA_FILE)) {
            return;
        }

        try (BufferedReader reader = Files.newBufferedReader(
                DATA_FILE, StandardCharsets.UTF_8)) {

            String line;
            boolean header = true;

            while ((line = reader.readLine()) != null) {

                if (header) {
                    header = false;
                    continue;
                }

                if (line.isBlank()) {
                    continue;
                }

                List<String> values = parseCsv(line);

                if (values.size() != 9) {
                    continue;
                }

                GameRecord game = new GameRecord(
                        values.get(0),
                        Integer.parseInt(values.get(1)),
                        Integer.parseInt(values.get(2)),
                        values.get(3),
                        Integer.parseInt(values.get(4)),
                        values.get(5),
                        values.get(6),
                        Double.parseDouble(values.get(7)),
                        values.get(8)
                );

                games.add(game);
            }

            updateStatistics();

        } catch (Exception e) {
            showError("Не вдалося завантажити історію: " + e.getMessage());
        }
    }

    private List<String> parseCsv(String line) {

        List<String> values = new ArrayList<>();
        StringBuilder value = new StringBuilder();

        boolean insideQuotes = false;

        for (int i = 0; i < line.length(); i++) {

            char c = line.charAt(i);

            if (c == '"') {

                if (insideQuotes && i + 1 < line.length()
                        && line.charAt(i + 1) == '"') {

                    value.append('"');
                    i++;

                } else {
                    insideQuotes = !insideQuotes;
                }

            } else if (c == ',' && !insideQuotes) {

                values.add(value.toString());
                value.setLength(0);

            } else {
                value.append(c);
            }
        }

        values.add(value.toString());

        return values;
    }

    private void displayHistory() {

        ResultsTextFlow.getChildren().clear();

        for (GameRecord game : games) {

            Text text = new Text(
                    "Гра №" + game.gameNumber + "\n" +
                            "Герой: " + game.hero + "\n" +
                            "Результат: " + game.result + "\n" +
                            "Позиція: " + game.positions + "\n" +
                            "Рейтинг: " + game.rating + "\n" +
                            "Зміна MMR: " + formatChange(game.ratingChange) + "\n" +
                            "Дата: " + game.timestamp + "\n" +
                            "-----------------------------\n"
            );

            text.setStyle("-fx-font-size: 16px;");

            ResultsTextFlow.getChildren().add(text);
        }
    }

    @FXML
    private void onResultButtonClick() {

        if (games.isEmpty()) {
            showInfo("Поки що немає жодної записаної гри.");
            return;
        }

        String statistics =
                "Статистика Dota 2\n\n" +
                        "Нікнейм: " + currentNickname + "\n" +
                        "Кількість ігор: " + games.size() + "\n" +
                        "Перемог: " + wins + "\n" +
                        "Даблів: " + doubles + "\n" +
                        "Початковий рейтинг: " + startRating + "\n" +
                        "Поточний рейтинг: " + currentRating + "\n" +
                        "Загальна зміна рейтингу: " +
                        formatChange(totalRatingChange) + "\n" +
                        "Зміна за останню гру: " +
                        formatChange(lastGameRatingChange);

        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle("Статистика Dota 2");
        alert.setHeaderText("Загальні результати");
        alert.setContentText(statistics);
        alert.showAndWait();
    }

    private String formatChange(double value) {
        return (value > 0 ? "+" : "") + value;
    }

    private void startMetricsServer() {

        try {

            metricsServer = HttpServer.create(
                    new InetSocketAddress("127.0.0.1", 9400), 0);

            metricsServer.createContext("/metrics", exchange -> {

                String response = generateMetrics();

                byte[] bytes = response.getBytes(StandardCharsets.UTF_8);

                exchange.getResponseHeaders().set(
                        "Content-Type",
                        "text/plain; version=0.0.4; charset=utf-8"
                );

                exchange.sendResponseHeaders(200, bytes.length);

                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(bytes);
                }
            });

            metricsServer.setExecutor(
                    Executors.newSingleThreadExecutor(r -> {
                        Thread thread = new Thread(r, "Prometheus-Metrics");
                        thread.setDaemon(true);
                        return thread;
                    })
            );

            metricsServer.start();

            System.out.println(
                    "Prometheus metrics available at http://localhost:9400/metrics"
            );

        } catch (IOException e) {
            System.err.println(
                    "Cannot start Prometheus metrics server: " + e.getMessage()
            );
        }
    }

    private String generateMetrics() {

        StringBuilder metrics = new StringBuilder();

        addMetric(metrics, "dota_games_total",
                "Total number of recorded Dota 2 games",
                games.size());

        addMetric(metrics, "dota_wins_total",
                "Total number of victories",
                wins);

        addMetric(metrics, "dota_double_results_total",
                "Total number of double results",
                doubles);

        addMetric(metrics, "dota_losses_total",
                "Total number of losses",
                losses);

        addMetric(metrics, "dota_current_rating",
                "Current Dota 2 rating",
                currentRating);

        addMetric(metrics, "dota_start_rating",
                "Initial Dota 2 rating",
                startRating);

        addMetric(metrics, "dota_total_rating_change",
                "Total rating change since the beginning",
                totalRatingChange);

        addMetric(metrics, "dota_last_game_rating_change",
                "Rating change in the last game",
                lastGameRatingChange);

        return metrics.toString();
    }

    private void addMetric(
            StringBuilder output,
            String name,
            String help,
            double value) {

        output.append("# HELP ")
                .append(name).append(" ")
                .append(help).append("\n");

        output.append("# TYPE ")
                .append(name).append(" gauge\n");

        output.append(name).append(" ")
                .append(value).append("\n\n");
    }

    private void showError(String message) {

        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("Помилка");
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    private void showInfo(String message) {

        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle("Інформація");
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    private static class GameRecord {

        String nickname;
        int startRating;
        int gameNumber;
        String hero;
        int rating;
        String result;
        String positions;
        double ratingChange;
        String timestamp;

        GameRecord(
                String nickname,
                int startRating,
                int gameNumber,
                String hero,
                int rating,
                String result,
                String positions,
                double ratingChange,
                String timestamp) {

            this.nickname = nickname;
            this.startRating = startRating;
            this.gameNumber = gameNumber;
            this.hero = hero;
            this.rating = rating;
            this.result = result;
            this.positions = positions;
            this.ratingChange = ratingChange;
            this.timestamp = timestamp;
        }
    }
}
