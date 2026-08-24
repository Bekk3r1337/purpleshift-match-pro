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
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Slider;
import javafx.scene.control.TextField;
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
import purpleshift.core.*;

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
    private final Label[][] tileMarkers = new Label[SIZE][SIZE];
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
    private boolean quickAnimations;
    private GameMode currentMode = GameMode.CAMPAIGN;
    private RunReplay replay;
    private PauseTransition autoHintTimer;
    private StackPane pauseOverlay;
    private final CustomLevelRepository customLevels = new CustomLevelRepository();
    private final LeaderboardService onlineLeaderboard = new OptionalOnlineLeaderboard();
    private final CloudSaveService cloudSave = new OptionalCloudSave();

    @Override
    public void start(Stage primaryStage) {
        RuntimeDiagnostics.installGlobalHandler();
        stage = primaryStage;
        progressData = SaveManager.loadProgress();
        achievementManager = new AchievementManager(progressData);
        loadImages();

        root = new StackPane();
        Scene scene = new Scene(root, 1280, 820);
        Runnable updateScale = () -> {
            double scale = Math.min(1.0, Math.min(scene.getWidth() / 1120.0, scene.getHeight() / 760.0));
            root.setScaleX(Math.max(0.72, scale));
            root.setScaleY(Math.max(0.72, scale));
        };
        scene.widthProperty().addListener((obs, oldValue, value) -> updateScale.run());
        scene.heightProperty().addListener((obs, oldValue, value) -> updateScale.run());
        scene.setOnKeyPressed(event -> {
            if (event.getCode() == KeyCode.ENTER && event.isAltDown()) {
                stage.setFullScreen(!stage.isFullScreen());
            } else if (event.getCode() == KeyCode.ESCAPE && session != null && !endingShown) {
                togglePause();
                event.consume();
            }
        });

        stage.setTitle("PurpleShift Match PRO 3.0");
        stage.setScene(scene);
        stage.setMinWidth(880);
        stage.setMinHeight(650);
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
        putImage(TileType.STORM_CRYSTAL, "/images/purple_core.png");
        putImage(TileType.MIRROR_CRATE, "/images/purple_box.png");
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
        Label version = label("За пределами смены - версия 3.0", 14, "#d9b8ff");

        Button continueButton = neonButton("ПРОДОЛЖИТЬ КАМПАНИЮ", 330);
        continueButton.setOnAction(event -> {
            int number = Math.min(progressData.unlockedLevel(), campaign.size());
            showBriefing(campaign.get(number - 1), false);
        });
        Button map = neonButton("КАРТА СМЕН", 330);
        map.setOnAction(event -> showCampaignMap());
        Button daily = neonButton("ЕЖЕДНЕВНАЯ СМЕНА", 330);
        daily.setOnAction(event -> showDailyChallenge());

        Button challenges = neonButton("ИСПЫТАНИЯ И ЭКСПЕДИЦИИ", 330);
        challenges.setOnAction(event -> showChallengeHub());

        HBox meta = new HBox(10,
                smallButton("ДЕРЕВО НАВЫКОВ", this::showSkillTree),
                smallButton("БАЗА", this::showBase));
        meta.setAlignment(Pos.CENTER);
        HBox meta2 = new HBox(10,
                smallButton("ДОСТИЖЕНИЯ", this::showAchievements),
                smallButton("АРХИВ", this::showArchive));
        meta2.setAlignment(Pos.CENTER);
        HBox meta3 = new HBox(10,
                smallButton("СТАТИСТИКА", this::showStatistics),
                smallButton("НАСТРОЙКИ", this::showSettings));
        meta3.setAlignment(Pos.CENTER);
        HBox meta4 = new HBox(10,
                smallButton("РЕДАКТОР УРОВНЕЙ", this::showLevelEditor),
                smallButton("ОБУЧЕНИЕ", () -> showTutorial(true)));
        meta4.setAlignment(Pos.CENTER);

        Button exit = ghostButton("ВЫХОД");
        exit.setOnAction(event -> Platform.exit());
        card.getChildren().addAll(title, version, continueButton, map, daily, challenges, meta, meta2, meta3, meta4, exit);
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
        int stars = progressData.bestStars(definition.number());
        Label score = label(best > 0 ? "★".repeat(stars) + "☆".repeat(Math.max(0, 3 - stars)) + "  " + best : "Не пройдено", 11, "#e1caff");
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

    private void showChallengeHub() {
        resetGameState();
        StackPane screen = backgroundScreen("/images/select.png");
        VBox card = panel(14, 28, 620);
        card.getChildren().addAll(title("ИСПЫТАНИЯ И ЭКСПЕДИЦИИ", 29),
                wrapped("Отдельные режимы не блокируют сюжетную кампанию.", 14, "#d9c6e8", 540));

        Button daily = neonButton("ЕЖЕДНЕВНАЯ СМЕНА", 340);
        daily.setOnAction(event -> showDailyChallenge());
        Button weekly = neonButton("НЕДЕЛЬНОЕ ИСПЫТАНИЕ", 340);
        weekly.setOnAction(event -> {
            LevelDefinition level = WeeklyChallengeFactory.create(LocalDate.now());
            showBriefing(level, GameMode.WEEKLY);
        });
        Button endless = neonButton("БЕСКОНЕЧНАЯ СМЕНА - РЕКОРД " + progressData.endlessBest(), 340);
        endless.setOnAction(event -> showBriefing(EndlessModeFactory.create(), GameMode.ENDLESS));
        Button expedition = neonButton("ПРОЦЕДУРНАЯ ЭКСПЕДИЦИЯ", 340);
        expedition.setOnAction(event -> showExpeditionSelect());
        Button seasonal = neonButton("СЕЗОННОЕ СОБЫТИЕ", 340);
        seasonal.setOnAction(event -> showBriefing(SeasonalEventFactory.create(LocalDate.now()), GameMode.SEASONAL));
        Button custom = neonButton("ПОЛЬЗОВАТЕЛЬСКИЕ УРОВНИ", 340);
        custom.setOnAction(event -> showCustomLevels());
        Button back = ghostButton("НАЗАД");
        back.setOnAction(event -> showMainMenu());
        card.getChildren().addAll(daily, weekly, seasonal, endless, expedition, custom, back);
        screen.getChildren().add(card);
        root.getChildren().setAll(screen);
    }

    private void showExpeditionSelect() {
        StackPane screen = backgroundScreen("/images/background.png");
        VBox card = panel(15, 30, 620);
        card.getChildren().addAll(title("ЭКСПЕДИЦИЯ В РАЗЛОМ", 28),
                wrapped("Выбери риск. Поле и препятствия генерируются из даты и сложности, поэтому маршрут можно повторить.", 15, "white", 540));
        HBox risks = new HBox(8);
        risks.setAlignment(Pos.CENTER);
        for (int risk = 1; risk <= 5; risk++) {
            int selectedRisk = risk;
            Button button = neonButton(Integer.toString(risk), 75);
            button.setOnAction(event -> showBriefing(ExpeditionFactory.create(LocalDate.now(), selectedRisk), GameMode.EXPEDITION));
            risks.getChildren().add(button);
        }
        Button back = ghostButton("НАЗАД");
        back.setOnAction(event -> showChallengeHub());
        card.getChildren().addAll(risks, back);
        screen.getChildren().add(card);
        root.getChildren().setAll(screen);
    }

    private void showCustomLevels() {
        StackPane screen = backgroundScreen("/images/select.png");
        VBox content = panel(12, 26, 760);
        content.getChildren().addAll(title("ПОЛЬЗОВАТЕЛЬСКИЕ УРОВНИ", 28),
                label("Каталог: " + customLevels.directory(), 11, "#bba8ca"));
        List<LevelDefinition> levels = customLevels.loadAll();
        for (LevelDefinition level : levels) {
            Button play = neonButton(level.title() + " - " + level.moves() + " ходов", 500);
            play.setOnAction(event -> showBriefing(level, GameMode.CUSTOM));
            content.getChildren().add(play);
        }
        if (levels.isEmpty()) content.getChildren().add(label("Пока нет сохранённых .pslevel", 14, "#c9b7d6"));
        HBox actions = new HBox(10, smallButton("СОЗДАТЬ УРОВЕНЬ", this::showLevelEditor),
                smallButton("НАЗАД", this::showChallengeHub));
        actions.setAlignment(Pos.CENTER);
        content.getChildren().add(actions);
        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.setStyle("-fx-background-color:transparent;-fx-background:transparent;");
        scroll.setMaxHeight(760);
        screen.getChildren().add(scroll);
        root.getChildren().setAll(screen);
    }

    private void showLevelEditor() {
        resetGameState();
        StackPane screen = backgroundScreen("/images/background.png");
        VBox card = panel(12, 26, 650);
        TextField name = new TextField("Моя аномальная смена");
        TextField moves = new TextField("22");
        TextField targetScore = new TextField("1500");
        TextField obstacleCount = new TextField("6");
        ComboBox<ObstacleType> obstacle = new ComboBox<>();
        obstacle.getItems().addAll(ObstacleType.TAPE, ObstacleType.LOCK, ObstacleType.ICE,
                ObstacleType.DAMAGED_BOX, ObstacleType.CONVEYOR_LEFT, ObstacleType.PORTAL,
                ObstacleType.TAPE_GENERATOR, ObstacleType.TRASH_COMPACTOR, ObstacleType.UNSTABLE_CELL);
        obstacle.setValue(ObstacleType.TAPE);
        ComboBox<LevelModifier> modifier = new ComboBox<>();
        modifier.getItems().addAll(LevelModifier.values());
        modifier.setValue(LevelModifier.NONE);
        card.getChildren().addAll(title("РЕДАКТОР УРОВНЕЙ", 28),
                label("Название", 13, "white"), name,
                label("Количество ходов", 13, "white"), moves,
                label("Цель по очкам", 13, "white"), targetScore,
                label("Препятствие и количество", 13, "white"), new HBox(8, obstacle, obstacleCount),
                label("Особое правило", 13, "white"), modifier);
        Button save = neonButton("СОХРАНИТЬ .PSLEVEL", 300);
        save.setOnAction(event -> {
            try {
                int moveCount = parseInt(moves.getText(), 22, 5, 99);
                int score = parseInt(targetScore.getText(), 1500, 100, 100_000);
                int count = parseInt(obstacleCount.getText(), 6, 1, 24);
                ObstacleType type = obstacle.getValue();
                int health = type == ObstacleType.ICE || type == ObstacleType.DAMAGED_BOX ? 2
                        : type == ObstacleType.TRASH_COMPACTOR ? 3 : type == ObstacleType.TAPE_GENERATOR ? 2 : 1;
                List<MissionSpec> missions = new ArrayList<>();
                missions.add(MissionSpec.score(score));
                if (type.isDamageable()) missions.add(MissionSpec.obstacle(type, count));
                int number = 50_000 + (int) (System.currentTimeMillis() % 10_000);
                LevelDefinition level = new LevelDefinition(number, name.getText().strip(), "Редактор",
                        "Пользовательская смена, созданная без изменения Java-кода.",
                        "Терминал загружает внешнюю накладную формата .pslevel.", moveCount, missions,
                        List.of(new ObstaclePlan(type, type == ObstacleType.PORTAL ? 2 : count, health)), 0, modifier.getValue());
                customLevels.save(level);
                toast("Уровень сохранён");
                showCustomLevels();
            } catch (RuntimeException | java.io.IOException error) {
                RuntimeDiagnostics.logError("Не удалось сохранить уровень", error);
                toast("Не удалось сохранить уровень");
            }
        });
        Button back = ghostButton("НАЗАД");
        back.setOnAction(event -> showMainMenu());
        card.getChildren().addAll(save, back);
        screen.getChildren().add(card);
        root.getChildren().setAll(screen);
    }

    private int parseInt(String text, int fallback, int min, int max) {
        try { return Math.max(min, Math.min(max, Integer.parseInt(text.strip()))); }
        catch (RuntimeException error) { return fallback; }
    }

    private void showBriefing(LevelDefinition definition, boolean daily) {
        LevelDefinition selected = daily ? definition : RouteVariantFactory.apply(definition, progressData.dominantRoute());
        showBriefing(selected, daily ? GameMode.DAILY : GameMode.CAMPAIGN);
    }

    private void showBriefing(LevelDefinition definition, GameMode mode) {
        StackPane screen = backgroundScreen("/images/background.png");
        VBox card = panel(18, 36, 720);
        card.getChildren().addAll(
                label(definition.zone().toUpperCase(), 15, "#c992ff"),
                title((mode == GameMode.CAMPAIGN ? "СМЕНА " + definition.number() + ": " : "") + definition.title(), 29),
                wrapped(definition.story(), 17, "#f5eaff", 620),
                wrapped(definition.description(), 15, "#d2bde1", 620),
                label("Ходы: " + definition.moves() + "   •   " + definition.modifier().title(), 15, "#ff99ee"),
                missionPreview(definition)
        );
        if (!definition.obstacles().isEmpty()) card.getChildren().add(obstaclePreview(definition));
        List<StoryDirector.Dialogue> dialogue = StoryDirector.briefingFor(definition);
        for (StoryDirector.Dialogue line : dialogue) {
            card.getChildren().add(wrapped(line.speaker() + ": «" + line.text() + "»", 14, "#ffd6ff", 620));
        }
        HBox buttons = new HBox(14);
        buttons.setAlignment(Pos.CENTER);
        Button start = neonButton("ПРИНЯТЬ СМЕНУ", 260);
        start.setOnAction(event -> startLevel(definition, mode));
        Button back = ghostButton("НАЗАД");
        back.setOnAction(event -> {
            if (mode == GameMode.DAILY) showDailyChallenge();
            else if (mode == GameMode.CAMPAIGN) showCampaignMap();
            else showChallengeHub();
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

    private VBox obstaclePreview(LevelDefinition definition) {
        VBox box = new VBox(3);
        box.setAlignment(Pos.CENTER_LEFT);
        definition.obstacles().stream().map(ObstaclePlan::type).distinct().forEach(type ->
                box.getChildren().add(label(type.label() + " - " + type.description(), 12, "#cbb7da")));
        return box;
    }

    private void startLevel(LevelDefinition definition, boolean daily) {
        startLevel(definition, daily ? GameMode.DAILY : GameMode.CAMPAIGN);
    }

    private void startLevel(LevelDefinition definition, GameMode mode) {
        currentMode = mode;
        session = new GameSession(definition, progressData, mode, carryPerk);
        replay = new RunReplay(session.boardSeed());
        carryPerk = null;
        progressData.recordGameStarted();
        SaveManager.saveProgress(progressData);
        selectedRow = -1;
        selectedCol = -1;
        inputLocked = false;
        paused = false;
        hammerMode = false;
        quickAnimations = false;
        endingShown = false;
        hintCells.clear();
        buildGameScreen();
        refreshBoard();
        if (mode == GameMode.CAMPAIGN && definition.number() == 1 && !progressData.tutorialCompleted()) showTutorial(false);
        scheduleAutoHint();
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
        Label level = label((currentMode == GameMode.CAMPAIGN ? "СМЕНА " + session.definition().number() : currentMode.title().toUpperCase()) +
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
        Button speed = ghostButton("x2");
        speed.setOnAction(event -> {
            quickAnimations = !quickAnimations;
            speed.setText(quickAnimations ? "x2 ВКЛ" : "x2");
        });
        top.getChildren().addAll(level, scoreLabel, movesLabel, modifierLabel, spacer, speed, pause, settings);
        if (currentMode == GameMode.ENDLESS) {
            Button finish = ghostButton("ЗАВЕРШИТЬ");
            finish.setOnAction(event -> showEndlessComplete());
            top.getChildren().add(finish);
        }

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
                delivery.setStyle("-fx-font-weight:bold;-fx-background-color:rgba(0,0,0,.45);-fx-background-radius:8;");
                StackPane.setAlignment(delivery, Pos.BOTTOM_RIGHT);
                cell.getChildren().addAll(tile, obstacle, delivery, selection);
                cell.setOnMouseClicked(event -> handleCellClick(r, c));
                grid.add(cell, col, row);
                cells[row][col] = cell;
                tileViews[row][col] = tile;
                selectionFrames[row][col] = selection;
                obstacleLabels[row][col] = obstacle;
                tileMarkers[row][col] = delivery;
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
            if (replay != null) replay.booster(BoosterType.HAMMER, row, col);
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

        TranslateTransition moveFirst = translate(first, (c2 - c1) * STEP, (r2 - r1) * STEP, animationDuration(SWAP_DURATION));
        TranslateTransition moveSecond = translate(second, (c1 - c2) * STEP, (r1 - r2) * STEP, animationDuration(SWAP_DURATION));
        ParallelTransition forward = new ParallelTransition(moveFirst, moveSecond);
        forward.setOnFinished(event -> {
            boolean accepted = session.board().swap(r1, c1, r2, c2);
            if (accepted) {
                if (replay != null) replay.swap(r1, c1, r2, c2);
                audio.playSwap();
                effectsLayer.getChildren().clear();
                tileViews[r1][c1].setOpacity(1);
                tileViews[r2][c2].setOpacity(1);
                refreshBoard();
                animateCascade(0);
                return;
            }
            TranslateTransition reverseFirst = translate(first, -(c2 - c1) * STEP, -(r2 - r1) * STEP, animationDuration(SWAP_DURATION));
            TranslateTransition reverseSecond = translate(second, -(c1 - c2) * STEP, -(r1 - r2) * STEP, animationDuration(SWAP_DURATION));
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
            if (info.megaLikeBigWipe()) {
                audio.playExplosion();
                flashScreen();
            }
            refreshBoard();
            animateSettle(() -> animateCascade(depth + 1));
        });
    }

    private String formatMultiplier(double value) { return String.format(java.util.Locale.ROOT, "%.1f", value); }

    private void animateRemoval(Set<Position> positions, Runnable done) {
        if (positions.isEmpty()) { done.run(); return; }
        audio.playMatch();
        if (progressData.reducedMotion()) { done.run(); return; }
        List<Animation> animations = new ArrayList<>();
        for (Position position : positions) {
            StackPane cell = cells[position.row()][position.col()];
            ScaleTransition scale = new ScaleTransition(animationDuration(REMOVE_DURATION), cell);
            scale.setFromX(1);
            scale.setFromY(1);
            scale.setToX(0.55);
            scale.setToY(0.55);
            scale.setAutoReverse(true);
            scale.setCycleCount(2);
            FadeTransition fade = new FadeTransition(animationDuration(REMOVE_DURATION), tileViews[position.row()][position.col()]);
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
        if (progressData.reducedMotion()) {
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
                    (move.toRow() - move.fromRow()) * STEP, animationDuration(FALL_DURATION)));
        }
        for (Board.Spawn spawn : step.spawns()) {
            hidden.add(new Position(spawn.row(), spawn.col()));
            ImageView flying = flyingTile(spawn.type());
            flying.setLayoutX(cellX(spawn.col()));
            flying.setLayoutY(-STEP);
            effectsLayer.getChildren().add(flying);
            TranslateTransition fall = new TranslateTransition(animationDuration(FALL_DURATION), flying);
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
        if (currentMode != GameMode.ENDLESS && session.level().isCompleted()) showLevelComplete();
        else if (session.board().getMovesLeft() <= 0) showGameOver();
        else scheduleAutoHint();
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
                Label marker = tileMarkers[r][c];
                marker.setText(progressData.colorblindMode() && type != null ? markerFor(type) : "");
                if (type == TileType.DELIVERY_CRATE) {
                    cells[r][c].setStyle("-fx-background-color:rgba(255,145,35,.38);-fx-background-radius:11;-fx-border-color:#ffbd5a;-fx-border-radius:11;");
                } else {
                    String background = progressData.highContrast() ? "rgba(0,0,0,.94)" : "rgba(32,8,52,.72)";
                    String border = progressData.highContrast() ? "white" : "rgba(255,255,255,.08)";
                    cells[r][c].setStyle("-fx-background-color:" + background + ";-fx-background-radius:11;" +
                            "-fx-border-color:" + border + ";-fx-border-radius:11;");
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
            case PORTAL -> "-fx-background-color:rgba(170,60,255,.38);-fx-text-fill:white;-fx-font-weight:bold;-fx-font-size:9;";
            case TAPE_GENERATOR -> "-fx-background-color:rgba(255,135,40,.74);-fx-text-fill:white;-fx-font-weight:bold;-fx-font-size:8;";
            case TRASH_COMPACTOR -> "-fx-background-color:rgba(70,74,84,.92);-fx-text-fill:#f2f2f2;-fx-font-weight:bold;-fx-font-size:8;";
            case UNSTABLE_CELL -> "-fx-background-color:rgba(255,0,190,.25);-fx-text-fill:#ffd5ff;-fx-font-size:8;";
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
                if (replay != null) replay.booster(type, -1, -1);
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
                if (replay != null) replay.booster(type, -1, -1);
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

    private void scheduleAutoHint() {
        if (autoHintTimer != null) autoHintTimer.stop();
        int seconds = progressData.autoHintSeconds();
        if (seconds <= 0 || session == null || inputLocked || endingShown) return;
        autoHintTimer = new PauseTransition(Duration.seconds(seconds));
        autoHintTimer.setOnFinished(event -> {
            if (!inputLocked && !paused && !endingShown && session != null) showHint();
        });
        autoHintTimer.play();
    }

    private Duration animationDuration(Duration base) {
        if (progressData.reducedMotion()) return Duration.millis(1);
        double factor = quickAnimations ? 0.45 : 1.0 / progressData.animationSpeed();
        return Duration.millis(Math.max(1, base.toMillis() * factor));
    }

    private String markerFor(TileType type) {
        return switch (type) {
            case GOFRA -> "Г";
            case PURPLE_BOX -> "Ф";
            case BARCODE -> "Ш";
            case ROHLYA -> "Р";
            case VEST -> "Ж";
            case FORM -> "Б";
            case PURPLE_CORE -> "Я";
            case STORM_CRYSTAL -> "К";
            case MIRROR_CRATE -> "ЗГ";
            case DELIVERY_CRATE -> "З";
            case LINE_HORIZONTAL -> "─";
            case LINE_VERTICAL -> "│";
            case BOMB -> "●";
            case MEGA_CORE -> "★";
        };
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
        int stars = ScoreRating.stars(session.definition(), session.board().getScore(), true);
        if (currentMode == GameMode.CAMPAIGN || currentMode == GameMode.DAILY) {
            progressData.recordVictory(session.definition().number(), session.board().getScore(), session.removedTiles(),
                    session.delivered(), boss, currentMode == GameMode.DAILY, stars);
        } else {
            progressData.recordChallenge(currentMode, challengePeriodKey(), session.definition().number(),
                    session.board().getScore(), session.removedTiles(), session.delivered(), true);
        }
        unlock("FIRST_WIN");
        if (boss) unlock("BOSS_BREAKER");
        if (session.definition().modifier() == LevelModifier.PURPLE_STORM || session.definition().modifier() == LevelModifier.STORM_SURGE) unlock("STORM_SURVIVOR");
        if (progressData.deliveries() >= 25) unlock("DELIVERY_MASTER");
        if (stars == 3) unlock("PERFECT_SHIFT");
        if (currentMode == GameMode.EXPEDITION) unlock("EXPEDITION");
        if (currentMode == GameMode.CAMPAIGN && session.definition().number() >= campaign.size()) unlock("CAMPAIGN_COMPLETE");
        unlockCodexForLevel();
        grantZoneReward();
        submitOnlineScore();
        SaveManager.saveProgress(progressData);

        VBox card = panel(15, 30, 520);
        card.getChildren().addAll(
                title(currentMode.title().toUpperCase() + " ЗАКРЫТА", 28),
                label("★".repeat(stars) + "☆".repeat(3 - stars), 28, "#ffe070"),
                label("Очки: " + session.board().getScore(), 21, "white"),
                label("Жетоны: " + progressData.perkTokens() + "   Ресурсы базы: " + progressData.supplyCredits(), 15, "#ffc4ff")
        );
        boolean finalCampaign = currentMode == GameMode.CAMPAIGN && session.definition().number() >= campaign.size();
        Button next = neonButton(currentMode == GameMode.CAMPAIGN && !finalCampaign ? "ПРОДОЛЖИТЬ" : finalCampaign ? "УВИДЕТЬ ФИНАЛ" : "В МЕНЮ", 280);
        next.setOnAction(event -> {
            root.getChildren().remove(root.getChildren().size() - 1);
            if (finalCampaign) showEnding();
            else if (currentMode == GameMode.CAMPAIGN && StoryDirector.hasChoiceAfter(session.definition().number())) showStoryChoice();
            else if (currentMode == GameMode.CAMPAIGN) showPerkChoice();
            else showMainMenu();
        });
        Button map = ghostButton(currentMode == GameMode.CAMPAIGN ? "КАРТА СМЕН" : "ИСПЫТАНИЯ");
        map.setOnAction(event -> { if (currentMode == GameMode.CAMPAIGN) showCampaignMap(); else showChallengeHub(); });
        card.getChildren().addAll(next, map);
        addModal(card);
    }

    private void grantZoneReward() {
        if (currentMode != GameMode.CAMPAIGN || session.definition().number() % 5 != 0) return;
        int level = progressData.perkLevel(PersistentPerk.BOOSTER_SUPPLY);
        int workshop = progressData.baseLevel(BaseUpgrade.WORKSHOP);
        progressData.grantBooster(BoosterType.HAMMER, 1 + level);
        progressData.grantBooster(BoosterType.SHUFFLE, 1 + workshop / 2);
        progressData.grantBooster(BoosterType.EXTRA_MOVES, level > 1 ? 2 : 1);
    }

    private String challengePeriodKey() {
        return currentMode == GameMode.WEEKLY ? WeeklyChallengeFactory.key(LocalDate.now()) : LocalDate.now().toString();
    }

    private void unlockCodexForLevel() {
        if (currentMode != GameMode.CAMPAIGN) return;
        int level = session.definition().number();
        if (level >= 2) progressData.unlockCodex(CodexEntry.FIRST_CORE);
        if (level >= 5) progressData.unlockCodex(CodexEntry.INFECTED_SCANNER);
        if (level >= 10) progressData.unlockCodex(CodexEntry.LIVING_CONVEYOR);
        if (level >= 22) progressData.unlockCodex(CodexEntry.FROZEN_TIME);
        if (level >= 45) progressData.unlockCodex(CodexEntry.MIRROR_WAREHOUSE);
        if (level >= 55) progressData.unlockCodex(CodexEntry.DISPATCHER);
        if (level >= 60) {
            progressData.unlockCodex(CodexEntry.STORM_HEART);
            progressData.unlockCodex(CodexEntry.OUTSIDE_SHIFT);
        }
        if (java.util.Arrays.stream(CodexEntry.values()).allMatch(progressData::hasCodex)) unlock("ARCHIVIST");
    }

    private void submitOnlineScore() {
        if (!onlineLeaderboard.online() || replay == null) return;
        ScoreSubmission submission = new ScoreSubmission(progressData.playerId(), progressData.playerAlias(), currentMode,
                session.definition().number(), session.board().getScore(), session.boardSeed(), replay.actionCount(), replay.actions(),
                replay.verificationHash(), "3.0.0");
        onlineLeaderboard.submit(submission);
    }

    private void showStoryChoice() {
        StackPane screen = backgroundScreen("/images/background.png");
        VBox card = panel(16, 32, 820);
        card.getChildren().addAll(title("РЕШЕНИЕ ПОСЛЕ СМЕНЫ", 29),
                wrapped("Выбор меняет очки маршрута и финал. Кампания при этом не блокирует остальные уровни.", 14, "#d8c5e7", 700));
        HBox choices = new HBox(12);
        choices.setAlignment(Pos.CENTER);
        for (StoryRoute route : List.of(StoryRoute.ORDER, StoryRoute.STORM, StoryRoute.PEOPLE)) {
            Button button = neonButton(route.title() + "\n" + route.description(), 240);
            button.setWrapText(true);
            button.setPrefHeight(95);
            button.setOnAction(event -> {
                progressData.addRoutePoint(route);
                unlock("ROUTE_CHOSEN");
                SaveManager.saveProgress(progressData);
                showPerkChoice();
            });
            choices.getChildren().add(button);
        }
        card.getChildren().add(choices);
        screen.getChildren().add(card);
        root.getChildren().setAll(screen);
    }

    private void showEnding() {
        String ending = StoryDirector.ending(progressData);
        progressData.setSelectedEnding(progressData.dominantRoute().name());
        SaveManager.saveProgress(progressData);
        StackPane screen = backgroundScreen("/images/background.png");
        VBox card = panel(18, 38, 760);
        card.getChildren().addAll(title("PURPLESHIFT MATCH PRO", 30), wrapped(ending, 18, "white", 660),
                label("Доминирующий путь: " + progressData.dominantRoute().title(), 15, "#ffc6ff"));
        Button continueGame = neonButton("ПРОДОЛЖИТЬ ЭКСПЕДИЦИИ", 320);
        continueGame.setOnAction(event -> showMainMenu());
        card.getChildren().add(continueGame);
        screen.getChildren().add(card);
        root.getChildren().setAll(screen);
    }

    private void showEndlessComplete() {
        if (endingShown || currentMode != GameMode.ENDLESS) return;
        endingShown = true;
        inputLocked = true;
        progressData.recordChallenge(GameMode.ENDLESS, LocalDate.now().toString(), session.definition().number(),
                session.board().getScore(), session.removedTiles(), session.delivered(), true);
        if (session.board().getScore() >= 5000) unlock("ENDLESS_5000");
        submitOnlineScore();
        SaveManager.saveProgress(progressData);
        VBox card = panel(14, 28, 500);
        card.getChildren().addAll(title("БЕСКОНЕЧНАЯ СМЕНА ЗАВЕРШЕНА", 26),
                label("Результат: " + session.board().getScore(), 20, "white"),
                label("Лучший результат: " + progressData.endlessBest(), 15, "#ffc4ff"));
        Button menu = neonButton("В МЕНЮ", 260);
        menu.setOnAction(event -> showMainMenu());
        card.getChildren().add(menu);
        addModal(card);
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
        if (currentMode == GameMode.CAMPAIGN || currentMode == GameMode.DAILY) {
            progressData.recordLoss(session.board().getScore(), session.removedTiles(), session.delivered());
        } else {
            progressData.recordChallenge(currentMode, challengePeriodKey(), session.definition().number(),
                    session.board().getScore(), session.removedTiles(), session.delivered(), false);
        }
        SaveManager.saveProgress(progressData);
        VBox card = panel(15, 30, 500);
        card.getChildren().addAll(title("СМЕНА НЕ ЗАКРЫТА", 28),
                label("Закончились ходы", 17, "white"), label("Очки: " + session.board().getScore(), 16, "#dfc6ef"));
        Button retry = neonButton("ПОВТОРИТЬ", 260);
        LevelDefinition definition = session.definition();
        GameMode mode = currentMode;
        retry.setOnAction(event -> startLevel(definition, mode));
        Button map = ghostButton(mode == GameMode.CAMPAIGN ? "КАРТА СМЕН" : "В МЕНЮ");
        map.setOnAction(event -> { if (mode == GameMode.CAMPAIGN) showCampaignMap(); else showMainMenu(); });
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
        Button map = ghostButton(currentMode == GameMode.CAMPAIGN ? "ВЫЙТИ НА КАРТУ" : "ВЫЙТИ В МЕНЮ");
        map.setOnAction(event -> { if (currentMode == GameMode.CAMPAIGN) showCampaignMap(); else showMainMenu(); });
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

    private void showBase() {
        resetGameState();
        StackPane screen = backgroundScreen("/images/background.png");
        VBox content = panel(15, 28, 860);
        content.getChildren().addAll(title("БАЗА МЕЖДУ СМЕНАМИ", 30),
                label("Ресурсы базы: " + progressData.supplyCredits(), 18, "#ffd0ff"));
        for (BaseUpgrade upgrade : BaseUpgrade.values()) {
            HBox row = new HBox(14);
            row.setAlignment(Pos.CENTER_LEFT);
            int level = progressData.baseLevel(upgrade);
            VBox info = new VBox(3, label(upgrade.title(), 17, "white"), wrapped(upgrade.description(), 13, "#d7c5e4", 500));
            HBox.setHgrow(info, Priority.ALWAYS);
            Label state = label(level + "/" + upgrade.maxLevel(), 14, "#ffc5ff");
            Button buy = neonButton(level >= upgrade.maxLevel() ? "МАКС." : "ПОСТРОИТЬ: " + upgrade.costForLevel(level), 190);
            buy.setDisable(level >= upgrade.maxLevel());
            buy.setOnAction(event -> {
                if (progressData.purchaseBaseUpgrade(upgrade)) {
                    unlock("BASE_BUILDER");
                    SaveManager.saveProgress(progressData);
                    showBase();
                } else toast("Не хватает ресурсов базы");
            });
            row.getChildren().addAll(info, state, buy);
            content.getChildren().add(row);
        }
        Button back = neonButton("НАЗАД", 230);
        back.setOnAction(event -> showMainMenu());
        content.getChildren().add(back);
        screen.getChildren().add(content);
        root.getChildren().setAll(screen);
    }

    private void showArchive() {
        resetGameState();
        StackPane screen = backgroundScreen("/images/select.png");
        VBox content = panel(12, 26, 820);
        content.getChildren().addAll(title("АРХИВ БЮРО", 30),
                label("МАРШРУТ: " + progressData.dominantRoute().title(), 16, "#ffb8ff"));
        for (CodexEntry entry : CodexEntry.values()) {
            boolean unlocked = progressData.hasCodex(entry);
            content.getChildren().add(wrapped((unlocked ? "◆ " + entry.title() + " - " + entry.description() : "◇ Неизученная запись"),
                    14, unlocked ? "#f3e7ff" : "#81778a", 730));
        }
        content.getChildren().add(label("ОФОРМЛЕНИЯ ПОЛЯ", 18, "#ff8dff"));
        HBox themes = new HBox(8);
        themes.setAlignment(Pos.CENTER);
        for (CosmeticTheme theme : CosmeticTheme.values()) {
            boolean unlocked = progressData.isThemeUnlocked(theme);
            Button button = neonButton(unlocked ? theme.title() : theme.title() + " - " + theme.cost(), 175);
            button.setWrapText(true);
            button.setOnAction(event -> {
                if (!progressData.isThemeUnlocked(theme) && !progressData.unlockTheme(theme)) {
                    toast("Не хватает ресурсов базы");
                    return;
                }
                progressData.setSelectedTheme(theme);
                SaveManager.saveProgress(progressData);
                showArchive();
            });
            themes.getChildren().add(button);
        }
        content.getChildren().add(themes);
        Button back = neonButton("НАЗАД", 230);
        back.setOnAction(event -> showMainMenu());
        content.getChildren().add(back);
        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.setStyle("-fx-background-color:transparent;-fx-background:transparent;");
        scroll.setMaxHeight(770);
        screen.getChildren().add(scroll);
        root.getChildren().setAll(screen);
    }

    private void showTutorial(boolean fromMenu) {
        List<String> steps = List.of(
                "1/6  МЕНЯЙ ФИШКИ\nВыбери две соседние фишки. Ход принимается, только если создаёт совпадение из трёх и более.",
                "2/6  СПЕЦФИШКИ\nЧетыре в ряд создают линию, пять - мегаядро, пересечение линий - бомбу.",
                "3/6  СОЧЕТАНИЯ\nМеняй местами две спецфишки. Каждая пара линий, бомб и мегаядер имеет собственный эффект.",
                "4/6  ПРЕПЯТСТВИЯ\nСкотч, лёд и замки снимаются совпадениями. Контейнеры и повреждённые коробки разрушаются рядом.",
                "5/6  ДОСТАВКА\nОсвободи путь под оранжевой коробкой, чтобы заказ опустился к нижней границе.",
                "6/6  ПРОГРЕСС\nЗвёзды дают ресурсы базы. Между сменами развивай навыки, базу и выбирай сюжетный маршрут."
        );
        showTutorialPage(steps, 0, fromMenu);
    }

    private void showTutorialPage(List<String> steps, int index, boolean fromMenu) {
        VBox card = panel(16, 30, 620);
        card.getChildren().addAll(title("ОБУЧЕНИЕ", 28), wrapped(steps.get(index), 17, "white", 540));
        Button next = neonButton(index + 1 >= steps.size() ? "ГОТОВО" : "ДАЛЬШЕ", 250);
        StackPane overlay = modal(card);
        next.setOnAction(event -> {
            if (fromMenu) {
                if (index + 1 >= steps.size()) {
                    progressData.setTutorialCompleted(true);
                    SaveManager.saveProgress(progressData);
                    showMainMenu();
                } else showTutorialPage(steps, index + 1, true);
            } else {
                root.getChildren().remove(overlay);
                if (index + 1 >= steps.size()) {
                    progressData.setTutorialCompleted(true);
                    SaveManager.saveProgress(progressData);
                    inputLocked = false;
                    scheduleAutoHint();
                } else showTutorialPage(steps, index + 1, false);
            }
        });
        card.getChildren().add(next);
        if (fromMenu) {
            StackPane screen = backgroundScreen("/images/background.png");
            screen.getChildren().add(card);
            root.getChildren().setAll(screen);
        } else {
            inputLocked = true;
            root.getChildren().add(overlay);
        }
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
                label("Идеальных смен: " + progressData.perfectLevels() + "   Бесконечный рекорд: " + progressData.endlessBest(), 15, "white"),
                label("Путь: " + progressData.dominantRoute().title() + "   Онлайн-рейтинг: " + (onlineLeaderboard.online() ? "подключён" : "backend не настроен"), 13, "#cbb8d8"),
                label("Облачное сохранение: " + (cloudSave.available() ? "подключено" : "backend не настроен"), 13, "#cbb8d8"),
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
        VBox card = panel(10, 24, 540);
        card.getChildren().add(title("НАСТРОЙКИ", 28));
        Slider music = new Slider(0, 1, progressData.musicVolume());
        Slider sfx = new Slider(0, 1, progressData.sfxVolume());
        Slider animationSpeed = new Slider(0.5, 2.5, progressData.animationSpeed());
        animationSpeed.setShowTickLabels(true);
        Slider autoHint = new Slider(0, 30, progressData.autoHintSeconds());
        autoHint.setBlockIncrement(5);
        autoHint.setShowTickLabels(true);
        TextField alias = new TextField(progressData.playerAlias());
        CheckBox enabled = new CheckBox("Включить музыку");
        enabled.setTextFill(Color.WHITE);
        enabled.setSelected(progressData.musicEnabled());
        CheckBox fullscreen = new CheckBox("Полноэкранный режим");
        fullscreen.setTextFill(Color.WHITE);
        fullscreen.setSelected(stage.isFullScreen());
        CheckBox reducedMotion = settingCheck("Уменьшить анимации", progressData.reducedMotion());
        CheckBox screenShake = settingCheck("Тряска поля при мощном взрыве", progressData.screenShake());
        CheckBox colorblind = settingCheck("Метки для различения фишек", progressData.colorblindMode());
        CheckBox highContrast = settingCheck("Высокая контрастность поля", progressData.highContrast());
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
        animationSpeed.valueProperty().addListener((obs, oldValue, value) -> progressData.setAnimationSpeed(value.doubleValue()));
        card.getChildren().addAll(label("Имя в локальных и будущих онлайн-рекордах", 13, "white"), alias,
                label("Музыка", 13, "white"), music, enabled, label("Эффекты", 13, "white"), sfx,
                label("Скорость анимаций", 13, "white"), animationSpeed,
                label("Автоподсказка, секунд. 0 - выключена", 13, "white"), autoHint,
                fullscreen, reducedMotion, screenShake, colorblind, highContrast);
        Button close = neonButton("СОХРАНИТЬ И ЗАКРЫТЬ", 280);
        StackPane modal = modal(card);
        close.setOnAction(event -> {
            progressData.setPlayerAlias(alias.getText());
            progressData.setAutoHintSeconds((int) Math.round(autoHint.getValue()));
            progressData.setReducedMotion(reducedMotion.isSelected());
            progressData.setScreenShake(screenShake.isSelected());
            progressData.setColorblindMode(colorblind.isSelected());
            progressData.setHighContrast(highContrast.isSelected());
            SaveManager.saveProgress(progressData);
            if (cloudSave.available()) cloudSave.upload(progressData);
            root.getChildren().remove(modal);
            refreshBoard();
            scheduleAutoHint();
        });
        card.getChildren().add(close);
        root.getChildren().add(modal);
    }

    private CheckBox settingCheck(String text, boolean selected) {
        CheckBox box = new CheckBox(text);
        box.setTextFill(Color.WHITE);
        box.setSelected(selected);
        return box;
    }

    private void resetGameState() {
        if (autoHintTimer != null) autoHintTimer.stop();
        session = null;
        paused = false;
        inputLocked = false;
        endingShown = false;
        hammerMode = false;
        selectedRow = -1;
        selectedCol = -1;
        hintCells.clear();
        replay = null;
    }

    private void unlock(String id) {
        if (achievementManager.unlock(id)) {
            audio.playAchievement();
            SaveManager.saveProgress(progressData);
            toast("Достижение открыто!");
        }
    }

    private void spawnParticles(int row, int col) {
        if (progressData.reducedMotion()) return;
        for (int i = 0; i < 7; i++) {
            Circle particle = new Circle(2.5 + Math.random() * 2.5, Color.web("#ff66ff"));
            particle.setLayoutX(cellX(col) + ICON / 2);
            particle.setLayoutY(cellY(row) + ICON / 2);
            effectsLayer.getChildren().add(particle);
            TranslateTransition move = translate(particle, (Math.random() - .5) * 100, (Math.random() - .5) * 100, animationDuration(Duration.millis(390)));
            FadeTransition fade = new FadeTransition(animationDuration(Duration.millis(390)), particle);
            fade.setToValue(0);
            ParallelTransition all = new ParallelTransition(move, fade);
            all.setOnFinished(event -> effectsLayer.getChildren().remove(particle));
            all.play();
        }
    }

    private void animateComboText(String text) {
        if (progressData.reducedMotion()) return;
        Label effect = title(text, 34);
        effect.setMouseTransparent(true);
        root.getChildren().add(effect);
        ScaleTransition scale = new ScaleTransition(animationDuration(Duration.millis(520)), effect);
        scale.setFromX(.4);
        scale.setFromY(.4);
        scale.setToX(1.35);
        scale.setToY(1.35);
        FadeTransition fade = new FadeTransition(animationDuration(Duration.millis(650)), effect);
        fade.setFromValue(1);
        fade.setToValue(0);
        ParallelTransition animation = new ParallelTransition(scale, fade);
        animation.setOnFinished(event -> root.getChildren().remove(effect));
        animation.play();
    }

    private void flashScreen() {
        if (progressData.reducedMotion()) return;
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
        shakeBoard();
    }

    private void shakeBoard() {
        if (!progressData.screenShake() || gameLayer == null) return;
        SequentialTransition shake = new SequentialTransition();
        for (int i = 0; i < 6; i++) {
            TranslateTransition step = new TranslateTransition(Duration.millis(35), gameLayer);
            step.setByX(i % 2 == 0 ? 7 : -7);
            shake.getChildren().add(step);
        }
        TranslateTransition reset = new TranslateTransition(Duration.millis(35), gameLayer);
        reset.setToX(0);
        shake.getChildren().add(reset);
        shake.play();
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
        String accent = progressData == null ? "#ff70ff" : progressData.selectedTheme().accent();
        box.setStyle("-fx-background-color:rgba(12,1,28,.86);-fx-background-radius:26;" +
                "-fx-border-color:" + accent + ";-fx-border-radius:26;-fx-border-width:2;");
        return box;
    }

    private Label title(String text, double size) {
        Label label = new Label(text);
        label.setFont(Font.font("Arial Black", size));
        String accent = progressData == null ? "#ff70ff" : progressData.selectedTheme().accent();
        label.setTextFill(Color.web(accent));
        label.setEffect(new DropShadow(22, Color.web(accent)));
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
        String dark = progressData == null ? "#6f2af0" : progressData.selectedTheme().dark();
        String accent = progressData == null ? "#d1119e" : progressData.selectedTheme().accent();
        button.setStyle("-fx-background-color:linear-gradient(to right," + dark + "," + accent + ");-fx-background-radius:18;-fx-cursor:hand;");
        button.setEffect(new DropShadow(13, Color.web(accent)));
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

    public static void main(String[] args) {
        if (java.util.Arrays.asList(args).contains("--diagnostics")) {
            if (!RuntimeDiagnostics.runSelfCheck()) System.exit(2);
            return;
        }
        launch();
    }
}
