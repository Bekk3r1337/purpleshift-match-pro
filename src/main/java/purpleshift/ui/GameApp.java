package purpleshift.ui;

import javafx.animation.Animation;
import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.ParallelTransition;
import javafx.animation.PauseTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.SequentialTransition;
import javafx.animation.TranslateTransition;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Slider;
import javafx.scene.effect.DropShadow;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
import javafx.scene.text.TextAlignment;
import javafx.stage.Stage;
import javafx.util.Duration;
import purpleshift.core.Achievement;
import purpleshift.core.AchievementManager;
import purpleshift.core.Board;
import purpleshift.core.BoosterType;
import purpleshift.core.CampaignFactory;
import purpleshift.core.DailyChallengeFactory;
import purpleshift.core.GameProgress;
import purpleshift.core.GameSession;
import purpleshift.core.LevelDefinition;
import purpleshift.core.LevelModifier;
import purpleshift.core.Mission;
import purpleshift.core.MissionSpec;
import purpleshift.core.ObstacleType;
import purpleshift.core.Perk;
import purpleshift.core.PersistentPerk;
import purpleshift.core.Position;
import purpleshift.core.SaveManager;
import purpleshift.core.TileType;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public final class GameApp extends Application {
    private static final int SIZE = 8;
    private static final double CELL = 70;
    private static final double GAP = 4;
    private static final double STEP = CELL + GAP;
    private static final double ICON = 61;
    private static final double FIELD = SIZE * STEP - GAP;
    private static final Duration SWAP_DURATION = Duration.millis(170);
    private static final Duration REMOVE_DURATION = Duration.millis(210);
    private static final Duration FALL_DURATION = Duration.millis(210);

    private final AudioManager audio = new AudioManager();
    private final Map<TileType, Image> images = new EnumMap<>(TileType.class);
    private final List<LevelDefinition> campaign = CampaignFactory.createCampaign();

    private Stage stage;
    private StackPane root;
    private GameProgress progressData;
    private AchievementManager achievementManager;
    private GameSession session;
    private Perk carryPerk;

    private GridPane grid;
    private Pane effectsLayer;
    private StackPane gameLayer;
    private final StackPane[][] cells = new StackPane[SIZE][SIZE];
    private final ImageView[][] tileViews = new ImageView[SIZE][SIZE];
    private final Rectangle[][] selectionFrames = new Rectangle[SIZE][SIZE];
    private final Label[][] obstacleLabels = new Label[SIZE][SIZE];
    private final Set<Position> hintCells = new HashSet<>();

    private Label scoreLabel;
    private Label movesLabel;
    private Label comboLabel;
    private Label modifierLabel;
    private ProgressBar missionProgress;
    private final List<Label> missionLabels = new ArrayList<>();
    private final Map<BoosterType, Button> boosterButtons = new EnumMap<>(BoosterType.class);

    private int selectedRow = -1;
    private int selectedCol = -1;
    private boolean inputLocked;
    private boolean paused;
    private boolean hammerMode;
    private boolean endingShown;
    private boolean currentDaily;
    private StackPane pauseOverlay;

    @Override
    public void start(Stage primaryStage) {
        stage = primaryStage;
        progressData = SaveManager.loadProgress();
        achievementManager = new AchievementManager(progressData);
        loadImages();

        root = new StackPane();
        Scene scene = new Scene(root, 1280, 820);
        scene.setOnKeyPressed(event -> {
            if (event.getCode() == KeyCode.ENTER && event.isAltDown()) {
                stage.setFullScreen(!stage.isFullScreen());
            } else if (event.getCode() == KeyCode.ESCAPE && session != null && !endingShown) {
                togglePause();
                event.consume();
            }
        });

        stage.setTitle("PurpleShift Match PRO 2.0");
        stage.setScene(scene);
        stage.setMinWidth(1000);
        stage.setMinHeight(720);
        stage.setFullScreen(progressData.fullscreen());
        stage.setFullScreenExitHint("");
        stage.fullScreenProperty().addListener((obs, oldValue, value) -> progressData.setFullscreen(value));
        stage.setOnCloseRequest(event -> {
            SaveManager.saveProgress(progressData);
            audio.dispose();
        });
        stage.show();

        audio.load(progressData);
        showMainMenu();
    }

    private void loadImages() {
        putImage(TileType.GOFRA, "/images/gofra.png");
        putImage(TileType.PURPLE_BOX, "/images/purple_box.png");
        putImage(TileType.BARCODE, "/images/barcode.png");
        putImage(TileType.ROHLYA, "/images/rohlya.png");
        putImage(TileType.VEST, "/images/vest.png");
        putImage(TileType.FORM, "/images/form.png");
        putImage(TileType.PURPLE_CORE, "/images/purple_core.png");
        putImage(TileType.LINE_HORIZONTAL, "/images/line_h.png");
        putImage(TileType.LINE_VERTICAL, "/images/line_v.png");
        putImage(TileType.BOMB, "/images/bomb.png");
        putImage(TileType.MEGA_CORE, "/images/mega_core.png");
        images.put(TileType.DELIVERY_CRATE, images.get(TileType.PURPLE_BOX));
    }

    private void putImage(TileType type, String path) {
        var stream = GameApp.class.getResourceAsStream(path);
        if (stream != null) images.put(type, new Image(stream));
    }

    private void showMainMenu() {
        resetGameState();
        StackPane screen = backgroundScreen("/images/background.png");
        VBox card = panel(24, 38, 440);

        Label title = title("PURPLESHIFT\nMATCH PRO", 36);
        title.setTextAlignment(TextAlignment.CENTER);
        Label version = label("Кампания Фиолетового Шторма - версия 2.0", 14, "#d9b8ff");

        Button continueButton = neonButton("ПРОДОЛЖИТЬ КАМПАНИЮ", 330);
        continueButton.setOnAction(event -> {
            int number = Math.min(progressData.unlockedLevel(), campaign.size());
            showBriefing(campaign.get(number - 1), false);
        });
        Button map = neonButton("КАРТА СМЕН", 330);
        map.setOnAction(event -> showCampaignMap());
        Button daily = neonButton("ЕЖЕДНЕВНАЯ СМЕНА", 330);
        daily.setOnAction(event -> showDailyChallenge());

        HBox meta = new HBox(10,
                smallButton("ДЕРЕВО НАВЫКОВ", this::showSkillTree),
                smallButton("ДОСТИЖЕНИЯ", this::showAchievements));
        meta.setAlignment(Pos.CENTER);
        HBox meta2 = new HBox(10,
                smallButton("СТАТИСТИКА", this::showStatistics),
                smallButton("НАСТРОЙКИ", this::showSettings));
        meta2.setAlignment(Pos.CENTER);

        Button exit = ghostButton("ВЫХОД");
        exit.setOnAction(event -> Platform.exit());
        card.getChildren().addAll(title, version, continueButton, map, daily, meta, meta2, exit);
        screen.getChildren().add(card);
        root.getChildren().setAll(screen);
        fadeIn(card);
    }

    private void showCampaignMap() {
        resetGameState();
        StackPane screen = backgroundScreen("/images/select.png");
        VBox content = new VBox(20);
        content.setAlignment(Pos.TOP_CENTER);
        content.setPadding(new Insets(28));
        content.getChildren().add(title("КАРТА СМЕН", 32));

        Map<String, List<LevelDefinition>> zones = new LinkedHashMap<>();
        for (LevelDefinition definition : campaign) {
            zones.computeIfAbsent(definition.zone(), ignored -> new ArrayList<>()).add(definition);
        }
        for (Map.Entry<String, List<LevelDefinition>> entry : zones.entrySet()) {
            VBox zone = panel(12, 18, 900);
            Label zoneTitle = label(entry.getKey(), 22, "#ff77ff");
            FlowPane cards = new FlowPane(12, 12);
            cards.setAlignment(Pos.CENTER);
            for (LevelDefinition definition : entry.getValue()) cards.getChildren().add(levelCard(definition));
            zone.getChildren().addAll(zoneTitle, cards);
            content.getChildren().add(zone);
        }
        Button back = neonButton("НАЗАД", 240);
        back.setOnAction(event -> showMainMenu());
        content.getChildren().add(back);

        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.setPannable(true);
        scroll.setStyle("-fx-background-color: transparent; -fx-background: transparent;");
        scroll.setMaxWidth(1020);
        scroll.setPrefHeight(760);
        screen.getChildren().add(scroll);
        root.getChildren().setAll(screen);
    }

    private Node levelCard(LevelDefinition definition) {
        boolean unlocked = progressData.isLevelUnlocked(definition.number());
        VBox card = new VBox(5);
        card.setAlignment(Pos.CENTER);
        card.setPrefSize(150, 118);
        card.setPadding(new Insets(8));
        card.setStyle(unlocked
                ? "-fx-background-color: linear-gradient(to bottom right,#6b25c9,#c92a9d);-fx-background-radius:16;-fx-cursor:hand;"
                : "-fx-background-color: rgba(30,22,45,.88);-fx-background-radius:16;-fx-border-color:#594866;-fx-border-radius:16;");
        Label number = label(unlocked ? Integer.toString(definition.number()) : "🔒", 26, unlocked ? "white" : "#8c7a98");
        Label name = label(definition.title(), 12, unlocked ? "white" : "#8c7a98");
        name.setWrapText(true);
        name.setTextAlignment(TextAlignment.CENTER);
        int best = progressData.bestScore(definition.number());
        Label score = label(best > 0 ? "Рекорд: " + best : "Не пройдено", 11, "#e1caff");
        card.getChildren().addAll(number, name, score);
        if (unlocked) {
            card.setOnMouseEntered(event -> card.setScaleX(1.05));
            card.setOnMouseExited(event -> card.setScaleX(1));
            card.setOnMouseClicked(event -> showBriefing(definition, false));
        }
        return card;
    }

    private void showDailyChallenge() {
        LevelDefinition daily = DailyChallengeFactory.create(LocalDate.now());
        StackPane screen = backgroundScreen("/images/select.png");
        VBox card = panel(18, 34, 650);
        card.getChildren().addAll(
                title("ЕЖЕДНЕВНАЯ СМЕНА", 30),
                label(LocalDate.now().format(DateTimeFormatter.ofPattern("dd.MM.yyyy")), 17, "#d9b8ff"),
                wrapped(daily.description(), 16, "white", 560),
                missionPreview(daily),
                label("Лучший результат сегодня: " + progressData.dailyBest(LocalDate.now().toString()), 15, "#ffccff")
        );
        Button play = neonButton("НАЧАТЬ", 280);
        play.setOnAction(event -> showBriefing(daily, true));
        Button back = ghostButton("НАЗАД");
        back.setOnAction(event -> showMainMenu());
        card.getChildren().addAll(play, back);
        screen.getChildren().add(card);
        root.getChildren().setAll(screen);
    }

    private void showBriefing(LevelDefinition definition, boolean daily) {
        StackPane screen = backgroundScreen("/images/background.png");
        VBox card = panel(18, 36, 720);
        card.getChildren().addAll(
                label(definition.zone().toUpperCase(), 15, "#c992ff"),
                title((daily ? "" : "СМЕНА " + definition.number() + ": ") + definition.title(), 29),
                wrapped(definition.story(), 17, "#f5eaff", 620),
                wrapped(definition.description(), 15, "#d2bde1", 620),
                label("Ходы: " + definition.moves() + "   •   " + definition.modifier().title(), 15, "#ff99ee"),
                missionPreview(definition)
        );
        HBox buttons = new HBox(14);
        buttons.setAlignment(Pos.CENTER);
        Button start = neonButton("ПРИНЯТЬ СМЕНУ", 260);
        start.setOnAction(event -> startLevel(definition, daily));
        Button back = ghostButton("НАЗАД");
        back.setOnAction(event -> {
            if (daily) showDailyChallenge();
            else showCampaignMap();
        });
        buttons.getChildren().addAll(start, back);
        card.getChildren().add(buttons);
        screen.getChildren().add(card);
        root.getChildren().setAll(screen);
    }

    private VBox missionPreview(LevelDefinition definition) {
        VBox box = new VBox(5);
        box.setAlignment(Pos.CENTER_LEFT);
        for (Mission mission : definition.createSession().getMissions()) {
            box.getChildren().add(label("• " + mission.objective() + " - " + mission.required(), 14, "white"));
        }
        return box;
    }

    private void startLevel(LevelDefinition definition, boolean daily) {
        currentDaily = daily;
        session = new GameSession(definition, progressData, daily, carryPerk);
        carryPerk = null;
        progressData.recordGameStarted();
        SaveManager.saveProgress(progressData);
        selectedRow = -1;
        selectedCol = -1;
        inputLocked = false;
        paused = false;
        hammerMode = false;
        endingShown = false;
        hintCells.clear();
        buildGameScreen();
        refreshBoard();
    }

    private void buildGameScreen() {
        grid = new GridPane();
        grid.setHgap(GAP);
        grid.setVgap(GAP);
        grid.setPrefSize(FIELD, FIELD);
        grid.setMinSize(FIELD, FIELD);
        grid.setMaxSize(FIELD, FIELD);
        effectsLayer = new Pane();
        effectsLayer.setMouseTransparent(true);
        effectsLayer.setPrefSize(FIELD, FIELD);
        effectsLayer.setMinSize(FIELD, FIELD);
        effectsLayer.setMaxSize(FIELD, FIELD);
        buildCells();

        gameLayer = new StackPane(grid, effectsLayer);
        gameLayer.setMinSize(FIELD, FIELD);
        gameLayer.setMaxSize(FIELD, FIELD);
        StackPane boardPanel = new StackPane(gameLayer);
        boardPanel.setPadding(new Insets(13));
        boardPanel.setStyle("-fx-background-color:rgba(5,0,16,.55);-fx-background-radius:24;" +
                "-fx-border-color:rgba(255,60,255,.45);-fx-border-radius:24;-fx-border-width:2;");

        VBox hud = buildHud();
        BorderPane layout = new BorderPane();
        layout.setTop(hud);
        layout.setCenter(boardPanel);
        layout.setBottom(buildBoosterBar());
        BorderPane.setAlignment(boardPanel, Pos.CENTER);
        layout.setPadding(new Insets(10, 24, 16, 24));
        layout.setStyle("-fx-background-image:url('/images/background.png');-fx-background-size:cover;-fx-background-position:center;");
        root.getChildren().setAll(layout);
    }

    private VBox buildHud() {
        VBox hud = new VBox(7);
        hud.setAlignment(Pos.CENTER);
        HBox top = new HBox(16);
        top.setAlignment(Pos.CENTER);
        Label level = label((currentDaily ? "ЕЖЕДНЕВНАЯ" : "СМЕНА " + session.definition().number()) +
                " - " + session.definition().title(), 18, "#ff77ff");
        scoreLabel = label("", 16, "white");
        movesLabel = label("", 16, "white");
        modifierLabel = label(session.definition().modifier().title(), 13, "#f1b3ff");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Button pause = ghostButton("ПАУЗА");
        pause.setOnAction(event -> togglePause());
        Button settings = ghostButton("⚙");
        settings.setOnAction(event -> showSettings());
        top.getChildren().addAll(level, scoreLabel, movesLabel, modifierLabel, spacer, pause, settings);

        missionProgress = new ProgressBar(0);
        missionProgress.setPrefWidth(620);
        VBox missions = new VBox(3);
        missions.setAlignment(Pos.CENTER);
        missionLabels.clear();
        for (Mission mission : session.level().getMissions()) {
            Label missionLabel = label(mission.getText(), 12, "white");
            missionLabels.add(missionLabel);
            missions.getChildren().add(missionLabel);
        }
        comboLabel = label("", 18, "#ff77ff");
        hud.getChildren().addAll(top, missionProgress, missions, comboLabel);
        return hud;
    }

    private HBox buildBoosterBar() {
        HBox bar = new HBox(10);
        bar.setAlignment(Pos.CENTER);
        bar.setPadding(new Insets(8));
        boosterButtons.clear();
        Button hint = neonButton("ПОДСКАЗКА", 145);
        hint.setOnAction(event -> showHint());
        bar.getChildren().add(hint);
        for (BoosterType type : BoosterType.values()) {
            Button button = neonButton("", 175);
            boosterButtons.put(type, button);
            button.setOnAction(event -> useBooster(type));
            bar.getChildren().add(button);
        }
        updateBoosterButtons();
        return bar;
    }

    private void buildCells() {
        for (int row = 0; row < SIZE; row++) {
            for (int col = 0; col < SIZE; col++) {
                int r = row;
                int c = col;
                StackPane cell = new StackPane();
                cell.setPrefSize(CELL, CELL);
                cell.setStyle("-fx-background-color:rgba(32,8,52,.72);-fx-background-radius:11;" +
                        "-fx-border-color:rgba(255,255,255,.08);-fx-border-radius:11;");
                ImageView tile = new ImageView();
                tile.setFitWidth(ICON);
                tile.setFitHeight(ICON);
                tile.setPreserveRatio(true);
                Rectangle selection = new Rectangle(CELL - 6, CELL - 6);
                selection.setArcWidth(13);
                selection.setArcHeight(13);
                selection.setFill(Color.TRANSPARENT);
                selection.setStrokeWidth(3);
                selection.setMouseTransparent(true);
                selection.setVisible(false);
                Label obstacle = new Label();
                obstacle.setMouseTransparent(true);
                obstacle.setWrapText(true);
                obstacle.setTextAlignment(TextAlignment.CENTER);
                obstacle.setAlignment(Pos.CENTER);
                obstacle.setMaxSize(CELL - 5, CELL - 5);
                Label delivery = label("", 9, "white");
                delivery.setMouseTransparent(true);
                cell.getChildren().addAll(tile, obstacle, delivery, selection);
                cell.setOnMouseClicked(event -> handleCellClick(r, c));
                grid.add(cell, col, row);
                cells[row][col] = cell;
                tileViews[row][col] = tile;
                selectionFrames[row][col] = selection;
                obstacleLabels[row][col] = obstacle;
            }
        }
    }

    private void handleCellClick(int row, int col) {
        if (inputLocked || paused || endingShown) return;
        hintCells.clear();
        if (hammerMode) {
            if (!progressData.useBooster(BoosterType.HAMMER)) {
                hammerMode = false;
                updateBoosterButtons();
                toast("Молотки закончились");
                return;
            }
            hammerMode = false;
            inputLocked = true;
            SaveManager.saveProgress(progressData);
            updateBoosterButtons();
            resolveMatch(session.board().hammer(row, col), 0);
            return;
        }
        if (selectedRow < 0) {
            selectedRow = row;
            selectedCol = col;
            refreshBoard();
            return;
        }
        if (selectedRow == row && selectedCol == col) {
            selectedRow = -1;
            selectedCol = -1;
            refreshBoard();
            return;
        }
        if (!session.board().areAdjacent(selectedRow, selectedCol, row, col)) {
            selectedRow = row;
            selectedCol = col;
            refreshBoard();
            return;
        }
        inputLocked = true;
        int r1 = selectedRow;
        int c1 = selectedCol;
        selectedRow = -1;
        selectedCol = -1;
        animateSwap(r1, c1, row, col);
    }

    private void animateSwap(int r1, int c1, int r2, int c2) {
        ImageView first = flyingTile(session.board().get(r1, c1));
        ImageView second = flyingTile(session.board().get(r2, c2));
        place(first, r1, c1);
        place(second, r2, c2);
        effectsLayer.getChildren().addAll(first, second);
        tileViews[r1][c1].setOpacity(0);
        tileViews[r2][c2].setOpacity(0);

        TranslateTransition moveFirst = translate(first, (c2 - c1) * STEP, (r2 - r1) * STEP, SWAP_DURATION);
        TranslateTransition moveSecond = translate(second, (c1 - c2) * STEP, (r1 - r2) * STEP, SWAP_DURATION);
        ParallelTransition forward = new ParallelTransition(moveFirst, moveSecond);
        forward.setOnFinished(event -> {
            boolean accepted = session.board().swap(r1, c1, r2, c2);
            if (accepted) {
                audio.playSwap();
                effectsLayer.getChildren().clear();
                tileViews[r1][c1].setOpacity(1);
                tileViews[r2][c2].setOpacity(1);
                refreshBoard();
                animateCascade(0);
                return;
            }
            TranslateTransition reverseFirst = translate(first, -(c2 - c1) * STEP, -(r2 - r1) * STEP, SWAP_DURATION);
            TranslateTransition reverseSecond = translate(second, -(c1 - c2) * STEP, -(r1 - r2) * STEP, SWAP_DURATION);
            ParallelTransition reverse = new ParallelTransition(reverseFirst, reverseSecond);
            reverse.setOnFinished(done -> {
                effectsLayer.getChildren().clear();
                tileViews[r1][c1].setOpacity(1);
                tileViews[r2][c2].setOpacity(1);
                refreshBoard();
                inputLocked = false;
            });
            reverse.play();
        });
        forward.play();
    }

    private TranslateTransition translate(Node node, double x, double y, Duration duration) {
        TranslateTransition transition = new TranslateTransition(duration, node);
        transition.setByX(x);
        transition.setByY(y);
        transition.setInterpolator(Interpolator.EASE_BOTH);
        return transition;
    }

    private void animateCascade(int depth) {
        Board.MatchResult result = session.board().findMatches();
        if (result.remove().isEmpty() && result.specialSpawns().isEmpty()) {
            comboLabel.setText("");
            Board.TurnEvent turnEvent = session.board().afterTurn();
            refreshBoard();
            if (!turnEvent.message().isBlank()) toast(turnEvent.message());
            if (!turnEvent.changed().isEmpty()) {
                Board.MatchResult eventMatch = session.board().findMatches();
                if (!eventMatch.remove().isEmpty() || !eventMatch.specialSpawns().isEmpty()) {
                    resolveMatch(eventMatch, Math.max(1, depth));
                    return;
                }
            }
            if (!session.board().hasPossibleMoves() && session.board().getMovesLeft() > 0) {
                inputLocked = true;
                toast("Нет доступных ходов - поле перемешано");
                PauseTransition pause = new PauseTransition(Duration.millis(550));
                pause.setOnFinished(event -> {
                    session.board().shuffleUntilPlayable();
                    refreshBoard();
                    finishTurn();
                });
                pause.play();
            } else {
                finishTurn();
            }
            return;
        }
        resolveMatch(result, depth);
    }

    private void resolveMatch(Board.MatchResult result, int depth) {
        Set<Position> expanded = session.board().previewExpandedRemoval(result);
        if (depth >= 1) {
            double multiplier = session.comboMultiplier(depth);
            comboLabel.setText(depth >= 2 ? "🔥 ULTRA COMBO x" + formatMultiplier(multiplier) : "COMBO x" + formatMultiplier(multiplier));
            animateComboText(comboLabel.getText());
        }
        animateRemoval(expanded, () -> {
            Board.ApplyInfo info = session.board().applyMatchResult(result, session.comboMultiplier(depth));
            session.acceptApplyInfo(info, depth);
            if (!info.removedCount().isEmpty()) unlock("FIRST_MATCH");
            if (depth >= 2) unlock("ULTRA_COMBO");
            if (session.board().getScore() >= 1000) unlock("1000_SCORE");
            if (info.megaLikeBigWipe()) flashScreen();
            refreshBoard();
            animateSettle(() -> animateCascade(depth + 1));
        });
    }

    private String formatMultiplier(double value) { return String.format(java.util.Locale.ROOT, "%.1f", value); }

    private void animateRemoval(Set<Position> positions, Runnable done) {
        if (positions.isEmpty()) { done.run(); return; }
        audio.playMatch();
        List<Animation> animations = new ArrayList<>();
        for (Position position : positions) {
            StackPane cell = cells[position.row()][position.col()];
            ScaleTransition scale = new ScaleTransition(REMOVE_DURATION, cell);
            scale.setFromX(1);
            scale.setFromY(1);
            scale.setToX(0.55);
            scale.setToY(0.55);
            scale.setAutoReverse(true);
            scale.setCycleCount(2);
            FadeTransition fade = new FadeTransition(REMOVE_DURATION, tileViews[position.row()][position.col()]);
            fade.setToValue(0.1);
            animations.add(new ParallelTransition(scale, fade));
            spawnParticles(position.row(), position.col());
        }
        ParallelTransition all = new ParallelTransition();
        all.getChildren().addAll(animations);
        all.setOnFinished(event -> {
            for (Position position : positions) {
                StackPane cell = cells[position.row()][position.col()];
                cell.setScaleX(1);
                cell.setScaleY(1);
                tileViews[position.row()][position.col()].setOpacity(1);
            }
            done.run();
        });
        all.play();
    }

    private void animateSettle(Runnable done) {
        Board.FallStep step = session.board().settle();
        session.acceptFallStep(step);
        if (!step.deliveries().isEmpty()) toast("Заказов доставлено: " + step.deliveries().size());
        if (step.moves().isEmpty() && step.spawns().isEmpty()) {
            refreshBoard();
            done.run();
            return;
        }

        effectsLayer.getChildren().clear();
        Set<Position> hidden = new HashSet<>();
        List<Animation> animations = new ArrayList<>();
        for (Board.TileMove move : step.moves()) {
            hidden.add(new Position(move.fromRow(), move.fromCol()));
            hidden.add(new Position(move.toRow(), move.toCol()));
            ImageView flying = flyingTile(move.type());
            place(flying, move.fromRow(), move.fromCol());
            effectsLayer.getChildren().add(flying);
            animations.add(translate(flying, (move.toCol() - move.fromCol()) * STEP,
                    (move.toRow() - move.fromRow()) * STEP, FALL_DURATION));
        }
        for (Board.Spawn spawn : step.spawns()) {
            hidden.add(new Position(spawn.row(), spawn.col()));
            ImageView flying = flyingTile(spawn.type());
            flying.setLayoutX(cellX(spawn.col()));
            flying.setLayoutY(-STEP);
            effectsLayer.getChildren().add(flying);
            TranslateTransition fall = new TranslateTransition(FALL_DURATION, flying);
            fall.setToY(cellY(spawn.row()) + STEP);
            fall.setInterpolator(Interpolator.EASE_OUT);
            animations.add(fall);
        }
        for (Position p : hidden) tileViews[p.row()][p.col()].setOpacity(0);
        ParallelTransition all = new ParallelTransition();
        all.getChildren().addAll(animations);
        all.setOnFinished(event -> {
            effectsLayer.getChildren().clear();
            for (Position p : hidden) tileViews[p.row()][p.col()].setOpacity(1);
            refreshBoard();
            done.run();
        });
        all.play();
    }

    private void finishTurn() {
        inputLocked = false;
        refreshBoard();
        if (session.level().isCompleted()) showLevelComplete();
        else if (session.board().getMovesLeft() <= 0) showGameOver();
    }

    private void refreshBoard() {
        if (session == null || grid == null) return;
        Board board = session.board();
        for (int r = 0; r < SIZE; r++) {
            for (int c = 0; c < SIZE; c++) {
                TileType type = board.get(r, c);
                ImageView view = tileViews[r][c];
                view.setImage(type == null ? null : images.get(type));
                view.setOpacity(1);
                Rectangle frame = selectionFrames[r][c];
                boolean selected = r == selectedRow && c == selectedCol;
                boolean hinted = hintCells.contains(new Position(r, c));
                frame.setVisible(selected || hinted || (hammerMode && !inputLocked));
                frame.setStroke(hinted ? Color.GOLD : hammerMode ? Color.ORANGE : Color.WHITE);
                updateObstacleLabel(r, c);
                if (type == TileType.DELIVERY_CRATE) {
                    cells[r][c].setStyle("-fx-background-color:rgba(255,145,35,.38);-fx-background-radius:11;-fx-border-color:#ffbd5a;-fx-border-radius:11;");
                } else {
                    cells[r][c].setStyle("-fx-background-color:rgba(32,8,52,.72);-fx-background-radius:11;" +
                            "-fx-border-color:rgba(255,255,255,.08);-fx-border-radius:11;");
                }
            }
        }
        scoreLabel.setText("Очки: " + board.getScore());
        movesLabel.setText("Ходы: " + board.getMovesLeft());
        modifierLabel.setText(session.definition().modifier().title());
        for (int i = 0; i < missionLabels.size(); i++) missionLabels.get(i).setText(session.level().getMissions().get(i).getText());
        missionProgress.setProgress(session.level().completionRatio());
        updateBoosterButtons();
    }

    private void updateObstacleLabel(int row, int col) {
        Board board = session.board();
        ObstacleType type = board.getObstacle(row, col);
        Label label = obstacleLabels[row][col];
        if (type == ObstacleType.NONE) {
            label.setText("");
            label.setStyle("");
            return;
        }
        String health = type.isConveyor() ? "" : " " + board.getObstacleHealth(row, col);
        label.setText(type.label() + health);
        String style = switch (type) {
            case TAPE -> "-fx-background-color:rgba(250,190,70,.38);-fx-text-fill:#fff1a8;-fx-font-weight:bold;-fx-font-size:9;";
            case LOCK -> "-fx-background-color:rgba(30,30,42,.58);-fx-text-fill:white;-fx-font-weight:bold;-fx-font-size:9;";
            case ICE -> "-fx-background-color:rgba(95,215,255,.38);-fx-text-fill:white;-fx-font-weight:bold;-fx-font-size:10;";
            case DAMAGED_BOX -> "-fx-background-color:rgba(116,63,35,.92);-fx-text-fill:#ffd2a0;-fx-font-weight:bold;-fx-font-size:8;";
            case CONVEYOR_LEFT, CONVEYOR_RIGHT -> "-fx-background-color:rgba(60,255,220,.18);-fx-text-fill:#73ffe8;-fx-font-size:18;";
            default -> "";
        };
        label.setStyle(style);
    }

    private void useBooster(BoosterType type) {
        if (inputLocked || endingShown) return;
        switch (type) {
            case HAMMER -> {
                if (progressData.boosterCount(type) <= 0) { toast("Молотки закончились"); return; }
                hammerMode = !hammerMode;
                selectedRow = -1;
                selectedCol = -1;
                refreshBoard();
                toast(hammerMode ? "Выбери клетку для удара" : "Молоток отменён");
            }
            case SHUFFLE -> {
                if (!progressData.useBooster(type)) { toast("Перемешивания закончились"); return; }
                inputLocked = true;
                session.board().shuffleUntilPlayable();
                SaveManager.saveProgress(progressData);
                FadeTransition fade = new FadeTransition(Duration.millis(360), gameLayer);
                fade.setFromValue(0.25);
                fade.setToValue(1);
                fade.setOnFinished(event -> { refreshBoard(); inputLocked = false; });
                fade.play();
            }
            case EXTRA_MOVES -> {
                if (!progressData.useBooster(type)) { toast("Бустеры ходов закончились"); return; }
                session.board().addMoves(3);
                SaveManager.saveProgress(progressData);
                refreshBoard();
                toast("Добавлено 3 хода");
            }
        }
    }

    private void showHint() {
        if (inputLocked || endingShown) return;
        hintCells.clear();
        session.board().findHint().ifPresentOrElse(hint -> {
            hintCells.add(hint.first());
            hintCells.add(hint.second());
            refreshBoard();
            PauseTransition pause = new PauseTransition(Duration.seconds(1.6));
            pause.setOnFinished(event -> { hintCells.clear(); refreshBoard(); });
            pause.play();
        }, () -> toast("Доступных ходов нет"));
    }

    private void updateBoosterButtons() {
        for (Map.Entry<BoosterType, Button> entry : boosterButtons.entrySet()) {
            BoosterType type = entry.getKey();
            entry.getValue().setText(type.title() + " [" + progressData.boosterCount(type) + "]");
        }
    }

    private void showLevelComplete() {
        if (endingShown) return;
        endingShown = true;
        inputLocked = true;
        boolean boss = session.definition().missions().stream().anyMatch(spec -> spec.kind() == MissionSpec.Kind.BOSS);
        progressData.recordVictory(session.definition().number(), session.board().getScore(), session.removedTiles(), session.delivered(), boss, currentDaily);
        unlock("FIRST_WIN");
        if (boss) unlock("BOSS_BREAKER");
        if (session.definition().modifier() == LevelModifier.PURPLE_STORM) unlock("STORM_SURVIVOR");
        if (progressData.deliveries() >= 25) unlock("DELIVERY_MASTER");
        if (!currentDaily && session.definition().number() >= campaign.size()) unlock("CAMPAIGN_COMPLETE");
        grantZoneReward();
        SaveManager.saveProgress(progressData);

        VBox card = panel(15, 30, 520);
        card.getChildren().addAll(
                title(currentDaily ? "ЕЖЕДНЕВНАЯ СМЕНА ЗАКРЫТА" : "СМЕНА ЗАКРЫТА", 28),
                label("Очки: " + session.board().getScore(), 21, "white"),
                label("Получен жетон навыка. Всего: " + progressData.perkTokens(), 15, "#ffc4ff")
        );
        Button next = neonButton(currentDaily || session.definition().number() >= campaign.size() ? "В МЕНЮ" : "ВЫБРАТЬ ПЕРК", 280);
        next.setOnAction(event -> {
            root.getChildren().remove(root.getChildren().size() - 1);
            if (currentDaily || session.definition().number() >= campaign.size()) showMainMenu();
            else showPerkChoice();
        });
        Button map = ghostButton("КАРТА СМЕН");
        map.setOnAction(event -> showCampaignMap());
        card.getChildren().addAll(next, map);
        addModal(card);
    }

    private void grantZoneReward() {
        if (currentDaily || session.definition().number() % 5 != 0) return;
        int level = progressData.perkLevel(PersistentPerk.BOOSTER_SUPPLY);
        progressData.grantBooster(BoosterType.HAMMER, 1 + level);
        progressData.grantBooster(BoosterType.SHUFFLE, 1);
        progressData.grantBooster(BoosterType.EXTRA_MOVES, level > 1 ? 2 : 1);
    }

    private void showPerkChoice() {
        List<Perk> pool = new ArrayList<>(List.of(Perk.values()));
        Collections.shuffle(pool);
        List<Perk> offered = pool.subList(0, 3);
        StackPane screen = backgroundScreen("/images/background.png");
        VBox card = panel(18, 34, 850);
        card.getChildren().addAll(title("ПЕРК НА СЛЕДУЮЩУЮ СМЕНУ", 28),
                label("Выбранный эффект применяется после создания нового поля", 14, "#d8c4e8"));
        HBox choices = new HBox(14);
        choices.setAlignment(Pos.CENTER);
        for (Perk perk : offered) {
            Button button = neonButton(perk.title, 240);
            button.setPrefHeight(85);
            button.setWrapText(true);
            button.setOnAction(event -> {
                carryPerk = perk;
                int nextNumber = Math.min(campaign.size(), session.definition().number() + 1);
                showBriefing(campaign.get(nextNumber - 1), false);
            });
            choices.getChildren().add(button);
        }
        Button skip = ghostButton("ПРОПУСТИТЬ");
        skip.setOnAction(event -> {
            carryPerk = null;
            int nextNumber = Math.min(campaign.size(), session.definition().number() + 1);
            showBriefing(campaign.get(nextNumber - 1), false);
        });
        card.getChildren().addAll(choices, skip);
        screen.getChildren().add(card);
        root.getChildren().setAll(screen);
    }

    private void showGameOver() {
        if (endingShown) return;
        endingShown = true;
        inputLocked = true;
        progressData.recordLoss(session.board().getScore(), session.removedTiles(), session.delivered());
        SaveManager.saveProgress(progressData);
        VBox card = panel(15, 30, 500);
        card.getChildren().addAll(title("СМЕНА НЕ ЗАКРЫТА", 28),
                label("Закончились ходы", 17, "white"), label("Очки: " + session.board().getScore(), 16, "#dfc6ef"));
        Button retry = neonButton("ПОВТОРИТЬ", 260);
        LevelDefinition definition = session.definition();
        boolean daily = currentDaily;
        retry.setOnAction(event -> startLevel(definition, daily));
        Button map = ghostButton(daily ? "В МЕНЮ" : "КАРТА СМЕН");
        map.setOnAction(event -> { if (daily) showMainMenu(); else showCampaignMap(); });
        card.getChildren().addAll(retry, map);
        addModal(card);
    }

    private void togglePause() {
        if (session == null || endingShown) return;
        if (paused) {
            paused = false;
            inputLocked = false;
            root.getChildren().remove(pauseOverlay);
            return;
        }
        paused = true;
        inputLocked = true;
        VBox card = panel(16, 28, 420);
        card.getChildren().add(title("ПАУЗА", 28));
        Button resume = neonButton("ПРОДОЛЖИТЬ", 260);
        resume.setOnAction(event -> togglePause());
        Button settings = neonButton("НАСТРОЙКИ", 260);
        settings.setOnAction(event -> showSettings());
        Button map = ghostButton("ВЫЙТИ НА КАРТУ");
        map.setOnAction(event -> showCampaignMap());
        card.getChildren().addAll(resume, settings, map);
        pauseOverlay = modal(card);
        root.getChildren().add(pauseOverlay);
    }

    private void showSkillTree() {
        StackPane screen = backgroundScreen("/images/background.png");
        VBox content = panel(18, 30, 900);
        Label tokens = label("Жетоны навыков: " + progressData.perkTokens(), 18, "#ffb5ff");
        content.getChildren().addAll(title("ДЕРЕВО НАВЫКОВ", 30), tokens);
        for (PersistentPerk perk : PersistentPerk.values()) {
            HBox row = new HBox(16);
            row.setAlignment(Pos.CENTER_LEFT);
            VBox text = new VBox(4, label(perk.title(), 18, "white"), wrapped(perk.description(), 13, "#dac7e8", 520));
            HBox.setHgrow(text, Priority.ALWAYS);
            int level = progressData.perkLevel(perk);
            Label state = label("Уровень " + level + "/" + perk.maxLevel(), 14, "#ffc0ff");
            Button buy = neonButton(level >= perk.maxLevel() ? "МАКС." : "УЛУЧШИТЬ: " + perk.costForLevel(level), 170);
            buy.setDisable(level >= perk.maxLevel());
            buy.setOnAction(event -> {
                if (progressData.purchasePerk(perk)) {
                    SaveManager.saveProgress(progressData);
                    showSkillTree();
                } else toast("Недостаточно жетонов");
            });
            row.getChildren().addAll(text, state, buy);
            content.getChildren().add(row);
        }
        Button back = neonButton("НАЗАД", 230);
        back.setOnAction(event -> showMainMenu());
        content.getChildren().add(back);
        screen.getChildren().add(content);
        root.getChildren().setAll(screen);
    }

    private void showAchievements() {
        StackPane screen = backgroundScreen("/images/select.png");
        VBox content = panel(13, 26, 760);
        content.getChildren().add(title("ДОСТИЖЕНИЯ", 30));
        for (Achievement achievement : achievementManager.getAll()) {
            String mark = achievement.isUnlocked() ? "🏆" : "🔒";
            String color = achievement.isUnlocked() ? "#ffe18a" : "#8c8195";
            content.getChildren().add(wrapped(mark + "  " + achievement.getTitle() + " - " + achievement.getDescription(), 15, color, 690));
        }
        Button back = neonButton("НАЗАД", 230);
        back.setOnAction(event -> showMainMenu());
        content.getChildren().add(back);
        screen.getChildren().add(content);
        root.getChildren().setAll(screen);
    }

    private void showStatistics() {
        StackPane screen = backgroundScreen("/images/background.png");
        VBox card = panel(12, 28, 720);
        card.getChildren().addAll(
                title("СТАТИСТИКА", 30),
                label("Сыграно: " + progressData.gamesPlayed() + "   Побед: " + progressData.gamesWon() + "   Поражений: " + progressData.gamesLost(), 15, "white"),
                label("Серия побед: " + progressData.currentWinStreak() + "   Лучшая серия: " + progressData.bestWinStreak(), 15, "white"),
                label("Всего очков: " + progressData.totalScore() + "   Убрано фишек: " + progressData.tilesRemoved(), 15, "white"),
                label("Доставлено заказов: " + progressData.deliveries() + "   Побеждено боссов: " + progressData.bossesDefeated(), 15, "white"),
                label("ЛОКАЛЬНАЯ ТАБЛИЦА ЛИДЕРОВ", 18, "#ff8dff")
        );
        DateTimeFormatter format = DateTimeFormatter.ofPattern("dd.MM.yyyy").withZone(ZoneId.systemDefault());
        int place = 1;
        for (GameProgress.ScoreEntry entry : progressData.leaderboard()) {
            card.getChildren().add(label(place++ + ". " + entry.score() + " - " + entry.mode() + " / " + entry.level() + " - " +
                    format.format(Instant.ofEpochSecond(entry.epochSecond())), 14, "#ead9f5"));
        }
        if (progressData.leaderboard().isEmpty()) card.getChildren().add(label("Здесь появятся лучшие результаты", 14, "#a997b5"));
        Button back = neonButton("НАЗАД", 230);
        back.setOnAction(event -> showMainMenu());
        card.getChildren().add(back);
        screen.getChildren().add(card);
        root.getChildren().setAll(screen);
    }

    private void showSettings() {
        VBox card = panel(18, 32, 500);
        card.getChildren().add(title("НАСТРОЙКИ", 28));
        Slider music = new Slider(0, 1, progressData.musicVolume());
        Slider sfx = new Slider(0, 1, progressData.sfxVolume());
        CheckBox enabled = new CheckBox("Включить музыку");
        enabled.setTextFill(Color.WHITE);
        enabled.setSelected(progressData.musicEnabled());
        CheckBox fullscreen = new CheckBox("Полноэкранный режим");
        fullscreen.setTextFill(Color.WHITE);
        fullscreen.setSelected(stage.isFullScreen());
        music.valueProperty().addListener((obs, oldValue, value) -> {
            progressData.setMusicVolume(value.doubleValue());
            audio.applySettings(progressData);
        });
        sfx.valueProperty().addListener((obs, oldValue, value) -> {
            progressData.setSfxVolume(value.doubleValue());
            audio.applySettings(progressData);
        });
        enabled.selectedProperty().addListener((obs, oldValue, value) -> {
            progressData.setMusicEnabled(value);
            audio.applySettings(progressData);
        });
        fullscreen.selectedProperty().addListener((obs, oldValue, value) -> stage.setFullScreen(value));
        card.getChildren().addAll(label("Музыка", 14, "white"), music, enabled, label("Эффекты", 14, "white"), sfx, fullscreen);
        Button close = neonButton("СОХРАНИТЬ И ЗАКРЫТЬ", 280);
        StackPane modal = modal(card);
        close.setOnAction(event -> {
            SaveManager.saveProgress(progressData);
            root.getChildren().remove(modal);
        });
        card.getChildren().add(close);
        root.getChildren().add(modal);
    }

    private void resetGameState() {
        session = null;
        paused = false;
        inputLocked = false;
        endingShown = false;
        hammerMode = false;
        selectedRow = -1;
        selectedCol = -1;
        hintCells.clear();
    }

    private void unlock(String id) {
        if (achievementManager.unlock(id)) {
            SaveManager.saveProgress(progressData);
            toast("Достижение открыто!");
        }
    }

    private void spawnParticles(int row, int col) {
        for (int i = 0; i < 7; i++) {
            Circle particle = new Circle(2.5 + Math.random() * 2.5, Color.web("#ff66ff"));
            particle.setLayoutX(cellX(col) + ICON / 2);
            particle.setLayoutY(cellY(row) + ICON / 2);
            effectsLayer.getChildren().add(particle);
            TranslateTransition move = translate(particle, (Math.random() - .5) * 100, (Math.random() - .5) * 100, Duration.millis(390));
            FadeTransition fade = new FadeTransition(Duration.millis(390), particle);
            fade.setToValue(0);
            ParallelTransition all = new ParallelTransition(move, fade);
            all.setOnFinished(event -> effectsLayer.getChildren().remove(particle));
            all.play();
        }
    }

    private void animateComboText(String text) {
        Label effect = title(text, 34);
        effect.setMouseTransparent(true);
        root.getChildren().add(effect);
        ScaleTransition scale = new ScaleTransition(Duration.millis(520), effect);
        scale.setFromX(.4);
        scale.setFromY(.4);
        scale.setToX(1.35);
        scale.setToY(1.35);
        FadeTransition fade = new FadeTransition(Duration.millis(650), effect);
        fade.setFromValue(1);
        fade.setToValue(0);
        ParallelTransition animation = new ParallelTransition(scale, fade);
        animation.setOnFinished(event -> root.getChildren().remove(effect));
        animation.play();
    }

    private void flashScreen() {
        Rectangle flash = new Rectangle();
        flash.widthProperty().bind(root.widthProperty());
        flash.heightProperty().bind(root.heightProperty());
        flash.setFill(Color.rgb(255, 0, 255, .26));
        flash.setMouseTransparent(true);
        root.getChildren().add(flash);
        FadeTransition fade = new FadeTransition(Duration.millis(260), flash);
        fade.setFromValue(1);
        fade.setToValue(0);
        fade.setOnFinished(event -> root.getChildren().remove(flash));
        fade.play();
    }

    private void toast(String text) {
        if (root == null || text == null || text.isBlank()) return;
        Label toast = label(text, 15, "white");
        toast.setPadding(new Insets(12, 22, 12, 22));
        toast.setStyle("-fx-background-color:rgba(28,5,45,.94);-fx-background-radius:18;-fx-border-color:#d850ff;-fx-border-radius:18;");
        StackPane.setAlignment(toast, Pos.BOTTOM_CENTER);
        StackPane.setMargin(toast, new Insets(0, 0, 30, 0));
        root.getChildren().add(toast);
        FadeTransition fade = new FadeTransition(Duration.millis(500), toast);
        fade.setDelay(Duration.seconds(1.25));
        fade.setToValue(0);
        fade.setOnFinished(event -> root.getChildren().remove(toast));
        fade.play();
    }

    private ImageView flyingTile(TileType type) {
        ImageView view = new ImageView(type == null ? null : images.get(type));
        view.setFitWidth(ICON);
        view.setFitHeight(ICON);
        view.setPreserveRatio(true);
        return view;
    }

    private void place(ImageView node, int row, int col) {
        node.setLayoutX(cellX(col));
        node.setLayoutY(cellY(row));
    }

    private double cellX(int col) { return col * STEP + (CELL - ICON) / 2; }
    private double cellY(int row) { return row * STEP + (CELL - ICON) / 2; }

    private StackPane backgroundScreen(String image) {
        StackPane screen = new StackPane();
        screen.setAlignment(Pos.CENTER);
        screen.setStyle("-fx-background-image:url('" + image + "');-fx-background-size:cover;-fx-background-position:center;");
        return screen;
    }

    private VBox panel(double spacing, double padding, double maxWidth) {
        VBox box = new VBox(spacing);
        box.setAlignment(Pos.CENTER);
        box.setPadding(new Insets(padding));
        box.setMaxWidth(maxWidth);
        box.setStyle("-fx-background-color:rgba(12,1,28,.86);-fx-background-radius:26;" +
                "-fx-border-color:rgba(255,70,255,.42);-fx-border-radius:26;-fx-border-width:2;");
        return box;
    }

    private Label title(String text, double size) {
        Label label = new Label(text);
        label.setFont(Font.font("Arial Black", size));
        label.setTextFill(Color.web("#ff70ff"));
        label.setEffect(new DropShadow(22, Color.web("#d500ff")));
        label.setTextAlignment(TextAlignment.CENTER);
        return label;
    }

    private Label label(String text, double size, String color) {
        Label label = new Label(text);
        label.setFont(Font.font("Arial", size));
        label.setTextFill(Color.web(color));
        return label;
    }

    private Label wrapped(String text, double size, String color, double width) {
        Label label = label(text, size, color);
        label.setWrapText(true);
        label.setMaxWidth(width);
        label.setTextAlignment(TextAlignment.CENTER);
        return label;
    }

    private Button neonButton(String text, double width) {
        Button button = new Button(text);
        button.setPrefWidth(width);
        button.setPrefHeight(45);
        button.setFont(Font.font("Arial", 14));
        button.setTextFill(Color.WHITE);
        button.setStyle("-fx-background-color:linear-gradient(to right,#6f2af0,#d1119e);-fx-background-radius:18;-fx-cursor:hand;");
        button.setEffect(new DropShadow(13, Color.web("#e400ff")));
        button.setOnMouseEntered(event -> { button.setScaleX(1.04); button.setScaleY(1.04); });
        button.setOnMouseExited(event -> { button.setScaleX(1); button.setScaleY(1); });
        return button;
    }

    private Button smallButton(String text, Runnable action) {
        Button button = neonButton(text, 200);
        button.setOnAction(event -> action.run());
        return button;
    }

    private Button ghostButton(String text) {
        Button button = new Button(text);
        button.setTextFill(Color.web("#ead9f5"));
        button.setFont(Font.font(13));
        button.setPadding(new Insets(9, 18, 9, 18));
        button.setStyle("-fx-background-color:rgba(255,255,255,.08);-fx-background-radius:14;-fx-border-color:rgba(255,255,255,.18);-fx-border-radius:14;-fx-cursor:hand;");
        return button;
    }

    private StackPane modal(Node content) {
        StackPane overlay = new StackPane(content);
        overlay.setStyle("-fx-background-color:rgba(0,0,0,.72);");
        return overlay;
    }

    private void addModal(Node content) { root.getChildren().add(modal(content)); }

    private void fadeIn(Node node) {
        FadeTransition fade = new FadeTransition(Duration.millis(350), node);
        fade.setFromValue(0);
        fade.setToValue(1);
        fade.play();
    }

    public static void main(String[] args) { launch(); }
}
