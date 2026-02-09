package purpleshift.ui;

import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.layout.*;
import javafx.stage.Stage;
import javafx.geometry.Pos;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.text.Font;
import javafx.scene.shape.Circle;
import javafx.scene.paint.Color;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.media.Media;
import javafx.scene.media.MediaPlayer;
import javafx.scene.media.AudioClip;
import javafx.animation.*;
import javafx.util.Duration;
import javafx.scene.effect.DropShadow;
import javafx.scene.shape.Rectangle;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyCode;

import purpleshift.core.*;

import java.util.*;

public class GameApp extends Application {

    private static final int SIZE = 8;

    private static final double CELL = 80;
    private static final double GAP  = 5;
    private static final double STEP = CELL + GAP;
    private static final double ICON = 70;

    private static final Duration SWAP_DUR  = Duration.millis(180);
    private static final Duration POP_DUR   = Duration.millis(120);
    private static final Duration FADE_DUR  = Duration.millis(140);
    private static final Duration FALL_DUR  = Duration.millis(220);
    private static final Duration SPAWN_DUR = Duration.millis(220);

    private Board board;

    // уровни
    private final List<Level> levels = new ArrayList<>();
    private Level currentLevelObj;
    private int currentLevel = 0;

    private StackPane root;

    private StackPane gameLayer;
    private GridPane grid;
    private Pane overlay;

    private StackPane[][] cellPanes = new StackPane[SIZE][SIZE];
    private ImageView[][] cellImages = new ImageView[SIZE][SIZE];

    private final Label scoreLabel  = new Label();
    private final Label movesLabel  = new Label();
    private final Label comboLabel  = new Label();

    private VBox missionBox;              // 👈 миссии на экране
    private final List<Label> missionLabels = new ArrayList<>();

    private ProgressBar progress;

    private final Map<TileType, Image> images = new HashMap<>();
    private MediaPlayer bgMusic;
    private AudioClip swapSound;
    private AudioClip matchSound;

    private int selectedRow = -1;
    private int selectedCol = -1;
    private boolean inputLocked = false;

    @Override
    public void start(Stage stage) {

        root = new StackPane();
        Scene scene = new Scene(root);
        Properties save = SaveManager.load();
        if (save != null) {
            musicVolume = Double.parseDouble(save.getProperty("musicVolume", "0.6"));
            sfxVolume = Double.parseDouble(save.getProperty("sfxVolume", "1.0"));
            musicEnabled = Boolean.parseBoolean(save.getProperty("musicEnabled", "true"));
        }

        stage.setTitle("PurpleShift Match PRO");
        stage.setScene(scene);

        stage.setFullScreen(true);
        stage.setFullScreenExitHint("");

        // 🔥 ALT + ENTER
        scene.setOnKeyPressed(event -> {
            if (event.getCode() == KeyCode.ENTER && event.isAltDown()) {
                stage.setFullScreen(!stage.isFullScreen());
            }
        });

        stage.show();

        loadAudio();
        generateLevels();
        showMainMenu();
    }


    // -------------------- LEVELS (MISSIONS) --------------------

    private void generateLevels() {
        levels.clear();

        // Пример прогрессии:
        // 1) удалять конкретные тайлы
        // 2) создавать спец
        // 3) делать комбо

        levels.add(new Level(20, List.of(
                new RemoveTileMission(TileType.GOFRA, 12),
                new RemoveTileMission(TileType.BARCODE, 10)
        )));

        levels.add(new Level(18, List.of(
                new RemoveTileMission(TileType.VEST, 12),
                new CreateSpecialMission(TileType.BOMB, 2)
        )));

        levels.add(new Level(16, List.of(
                new CreateSpecialMission(TileType.LINE_HORIZONTAL, 2),
                new ComboMission(2, 1) // depth>=2 один раз
        )));

        // дальше можно генерить автоскейлом
        for (int i = 4; i <= 20; i++) {
            int moves = Math.max(12, 20 - (i / 2));
            levels.add(new Level(moves, List.of(
                    new RemoveTileMission(TileType.PURPLE_BOX, 10 + i),
                    new CreateSpecialMission(TileType.BOMB, Math.max(1, i / 6))
            )));
        }
    }

    // -------------------- AUDIO --------------------

    private void loadAudio() {

        try {
            Media bg = new Media(getClass().getResource("/audio/background.mp3").toExternalForm());
            bgMusic = new MediaPlayer(bg);
            bgMusic.setCycleCount(MediaPlayer.INDEFINITE);
            bgMusic.setVolume(musicVolume);
            bgMusic.play();
            bgMusic.setVolume(musicEnabled ? musicVolume : 0);
        } catch (Exception ignored) {}

        try {
            swapSound  = new AudioClip(getClass().getResource("/audio/swap.mp3").toExternalForm());
            matchSound = new AudioClip(getClass().getResource("/audio/match.wav").toExternalForm());

            swapSound.setVolume(sfxVolume);
            matchSound.setVolume(sfxVolume);

        } catch (Exception ignored) {}
    }
    private double musicVolume = 0.6;
    private double sfxVolume = 1.0;
    private boolean musicEnabled = true;




    // -------------------- MENUS --------------------

    private void showMainMenu() {
        StackPane container = new StackPane();
        container.setAlignment(Pos.CENTER);

        container.setStyle("""
            -fx-background-image: url('/images/background.png');
            -fx-background-size: cover;
            -fx-background-position: center center;
        """);

        VBox card = new VBox(30);
        card.setAlignment(Pos.CENTER);
        card.setPadding(new Insets(50));
        card.setMaxWidth(360);

        card.setStyle("""
            -fx-background-color: rgba(15, 0, 30, 0.65);
            -fx-background-radius: 25;
            -fx-border-color: rgba(255, 0, 255, 0.3);
            -fx-border-width: 2;
            -fx-border-radius: 25;
        """);

        Label title = new Label("PURPLESHIFT\nMATCH PRO");
        title.setFont(Font.font("Arial Black", 32));
        title.setTextFill(Color.web("#ff66ff"));
        title.setAlignment(Pos.CENTER);
        title.setTextAlignment(javafx.scene.text.TextAlignment.CENTER);
        title.setStyle("""
            -fx-effect: dropshadow(gaussian, #ff00ff, 25, 0.7, 0, 0);
        """);

        ScaleTransition pulse = new ScaleTransition(Duration.seconds(2), title);
        pulse.setFromX(1);
        pulse.setFromY(1);
        pulse.setToX(1.05);
        pulse.setToY(1.05);
        pulse.setAutoReverse(true);
        pulse.setCycleCount(Animation.INDEFINITE);
        pulse.play();

        Button play = createNeonButton("ИГРАТЬ");
        play.setOnAction(e -> startGame());

        Button level = createNeonButton("ВЫБОР УРОВНЯ");
        level.setOnAction(e -> showLevelSelect());
        Button settings = createNeonButton("НАСТРОЙКИ");
        settings.setOnAction(e -> {
            settingsFromGame = false;
            showSettings();
        });



        Button exit = createNeonButton("ВЫХОД");
        exit.setOnAction(e -> System.exit(0));

        card.getChildren().addAll(title, play, level, settings, exit);
        container.getChildren().add(card);

        root.getChildren().setAll(container);

        FadeTransition fade = new FadeTransition(Duration.millis(400), card);
        fade.setFromValue(0);
        fade.setToValue(1);
        fade.play();
    }
    private StackPane settingsOverlay;

    private void showSettings() {

        VBox panel = new VBox(25);
        panel.setAlignment(Pos.CENTER);
        panel.setPadding(new Insets(40));
        panel.setMaxWidth(450);

        panel.setStyle("""
        -fx-background-color: rgba(15,0,35,0.85);
        -fx-background-radius: 28;
        -fx-border-color: rgba(255,0,255,0.35);
        -fx-border-radius: 28;
        -fx-border-width: 2;
    """);

        Label title = new Label("НАСТРОЙКИ");
        title.setFont(Font.font("Arial Black", 28));
        title.setTextFill(Color.web("#ff66ff"));

        // --- Музыка ---
        Slider musicSlider = new Slider(0, 1, musicVolume);
        musicSlider.setPrefWidth(300);

        musicSlider.valueProperty().addListener((obs, o, n) -> {
            musicVolume = n.doubleValue();
            if (bgMusic != null)
                bgMusic.setVolume(musicEnabled ? musicVolume : 0);
        });

        CheckBox musicToggle = new CheckBox("Включить музыку");
        musicToggle.setTextFill(Color.WHITE);
        musicToggle.setSelected(musicEnabled);

        musicToggle.selectedProperty().addListener((obs, o, n) -> {
            musicEnabled = n;
            if (bgMusic != null)
                bgMusic.setVolume(musicEnabled ? musicVolume : 0);
        });

        // --- Эффекты ---
        Slider sfxSlider = new Slider(0, 1, sfxVolume);
        sfxSlider.setPrefWidth(300);

        sfxSlider.valueProperty().addListener((obs, o, n) -> {
            sfxVolume = n.doubleValue();
            if (swapSound != null) swapSound.setVolume(sfxVolume);
            if (matchSound != null) matchSound.setVolume(sfxVolume);
        });

        // --- Полноэкран ---
        Stage stage = (Stage) root.getScene().getWindow();

        CheckBox fullscreenToggle = new CheckBox("Полноэкранный режим");
        fullscreenToggle.setTextFill(Color.WHITE);
        fullscreenToggle.setSelected(stage.isFullScreen());

        fullscreenToggle.selectedProperty().addListener((obs, o, n) -> {
            stage.setFullScreen(n);
        });

        Button closeBtn = createNeonButton("ЗАКРЫТЬ");
        closeBtn.setOnAction(e -> {

            SaveManager.saveSettings(musicVolume, sfxVolume, musicEnabled);

            root.getChildren().remove(settingsOverlay);

            if (settingsFromGame) {
                // если были в паузе — просто остаёмся в паузе
                return;
            }
        });


        panel.getChildren().addAll(
                title,
                new Label("Музыка"),
                musicSlider,
                musicToggle,
                new Label("Эффекты"),
                sfxSlider,
                fullscreenToggle,
                closeBtn
        );

        settingsOverlay = new StackPane(panel);
        settingsOverlay.setStyle("-fx-background-color: rgba(0,0,0,0.6);");

        root.getChildren().add(settingsOverlay);
    }

    private Button createNeonButton(String text) {
        Button btn = new Button(text);
        btn.setPrefWidth(250);
        btn.setPrefHeight(48);

        btn.setFont(Font.font("Arial", 16));
        btn.setTextFill(Color.WHITE);

        btn.setStyle("""
            -fx-background-color: linear-gradient(to right, #7b2ff7, #f107a3);
            -fx-background-radius: 20;
            -fx-cursor: hand;
        """);

        btn.setEffect(new DropShadow(
                javafx.scene.effect.BlurType.GAUSSIAN,
                Color.web("#ff00ff"),
                20, 0.6, 0, 0
        ));

        btn.setOnMouseEntered(e -> {
            ScaleTransition st = new ScaleTransition(Duration.millis(150), btn);
            st.setToX(1.08);
            st.setToY(1.08);
            st.play();
        });

        btn.setOnMouseExited(e -> {
            ScaleTransition st = new ScaleTransition(Duration.millis(150), btn);
            st.setToX(1);
            st.setToY(1);
            st.play();
        });

        return btn;
    }
    private void spawnParticles(int row, int col) {

        for (int i = 0; i < 10; i++) {

            Circle particle = new Circle(3 + Math.random() * 3, Color.web("#ff66ff"));
            particle.setOpacity(0.9);

            particle.setLayoutX(cellCenterX(col) + ICON / 2 - 35);
            particle.setLayoutY(cellCenterY(row) + ICON / 2 - 35);

            overlay.getChildren().add(particle);

            double dx = (Math.random() - 0.5) * 120;
            double dy = (Math.random() - 0.5) * 120;

            TranslateTransition tt = new TranslateTransition(Duration.millis(400), particle);
            tt.setByX(dx);
            tt.setByY(dy);
            tt.setInterpolator(Interpolator.EASE_OUT);

            FadeTransition ft = new FadeTransition(Duration.millis(400), particle);
            ft.setToValue(0);

            ParallelTransition pt = new ParallelTransition(tt, ft);
            pt.setOnFinished(e -> overlay.getChildren().remove(particle));
            pt.play();
        }
    }


    private void showLevelSelect() {
        StackPane container = new StackPane();
        container.setAlignment(Pos.CENTER);

        container.setStyle("""
            -fx-background-image: url('/images/select.png');
            -fx-background-size: cover;
            -fx-background-position: center center;
        """);

        VBox wrapper = new VBox(30);
        wrapper.setAlignment(Pos.CENTER);

        Label title = new Label("ВЫБЕРИ УРОВЕНЬ");
        title.setFont(Font.font("Arial Black", 34));
        title.setTextFill(Color.web("#ff66ff"));
        title.setStyle("""
            -fx-effect: dropshadow(gaussian, #ff00ff, 35, 0.8, 0, 0);
        """);

        GridPane levelGrid = new GridPane();
        levelGrid.setHgap(25);
        levelGrid.setVgap(25);
        levelGrid.setAlignment(Pos.CENTER);

        int columns = 4;

        for (int i = 0; i < levels.size(); i++) {
            int levelIndex = i;
            int row = i / columns;
            int col = i % columns;

            StackPane levelCard = new StackPane();
            levelCard.setPrefSize(120, 120);

            levelCard.setStyle("""
                -fx-background-color: linear-gradient(to bottom right, #7b2ff7, #f107a3);
                -fx-background-radius: 20;
                -fx-cursor: hand;
            """);

            levelCard.setEffect(new DropShadow(
                    javafx.scene.effect.BlurType.GAUSSIAN,
                    Color.web("#ff00ff"),
                    20, 0.6, 0, 0
            ));

            Label num = new Label(String.valueOf(i + 1));
            num.setFont(Font.font("Arial Black", 32));
            num.setTextFill(Color.WHITE);

            levelCard.getChildren().add(num);

            levelCard.setOnMouseEntered(e -> {
                ScaleTransition st = new ScaleTransition(Duration.millis(150), levelCard);
                st.setToX(1.12);
                st.setToY(1.12);
                st.play();
            });

            levelCard.setOnMouseExited(e -> {
                ScaleTransition st = new ScaleTransition(Duration.millis(150), levelCard);
                st.setToX(1);
                st.setToY(1);
                st.play();
            });

            levelCard.setOnMouseClicked(e -> {
                currentLevel = levelIndex;
                startGame();
            });

            levelGrid.add(levelCard, col, row);
        }

        Button back = createNeonButton("НАЗАД");
        back.setOnAction(e -> showMainMenu());

        wrapper.getChildren().addAll(title, levelGrid, back);
        container.getChildren().add(wrapper);
        root.getChildren().setAll(container);

        FadeTransition fade = new FadeTransition(Duration.millis(350), wrapper);
        fade.setFromValue(0);
        fade.setToValue(1);
        fade.play();
    }

    // -------------------- GAME START --------------------

    private void startGame() {
        currentLevelObj = levels.get(currentLevel);

        board = new Board(SIZE, SIZE);
        board.setMoves(currentLevelObj.getMoves());

        selectedRow = -1;
        selectedCol = -1;
        inputLocked = false;

        loadImages();
        buildGameUI();
        refreshBoard();
    }

    private void loadImages() {
        images.clear();

        images.put(TileType.GOFRA, new Image(Objects.requireNonNull(getClass().getResourceAsStream("/images/gofra.png"))));
        images.put(TileType.PURPLE_BOX, new Image(Objects.requireNonNull(getClass().getResourceAsStream("/images/purple_box.png"))));
        images.put(TileType.BARCODE, new Image(Objects.requireNonNull(getClass().getResourceAsStream("/images/barcode.png"))));
        images.put(TileType.ROHLYA, new Image(Objects.requireNonNull(getClass().getResourceAsStream("/images/rohlya.png"))));
        images.put(TileType.VEST, new Image(Objects.requireNonNull(getClass().getResourceAsStream("/images/vest.png"))));
        images.put(TileType.FORM, new Image(Objects.requireNonNull(getClass().getResourceAsStream("/images/form.png"))));

        images.put(TileType.LINE_HORIZONTAL, new Image(Objects.requireNonNull(getClass().getResourceAsStream("/images/line_h.png"))));
        images.put(TileType.LINE_VERTICAL, new Image(Objects.requireNonNull(getClass().getResourceAsStream("/images/line_v.png"))));
        images.put(TileType.BOMB, new Image(Objects.requireNonNull(getClass().getResourceAsStream("/images/bomb.png"))));
        images.put(TileType.MEGA_CORE, new Image(Objects.requireNonNull(getClass().getResourceAsStream("/images/mega_core.png"))));
    }

    // -------------------- UI BUILD --------------------
    private Rectangle[][] selectionRects = new Rectangle[SIZE][SIZE];

    private void buildGameUI() {

        double FIELD = SIZE * STEP - GAP;

        // GRID
        grid = new GridPane();
        grid.setHgap(GAP);
        grid.setVgap(GAP);
        grid.setPrefSize(FIELD, FIELD);
        grid.setMinSize(FIELD, FIELD);
        grid.setMaxSize(FIELD, FIELD);

        overlay = new Pane();
        overlay.setPrefSize(FIELD, FIELD);
        overlay.setMinSize(FIELD, FIELD);
        overlay.setMaxSize(FIELD, FIELD);
        overlay.setMouseTransparent(true);

        buildGridCells();

        // фиксированное поле
        gameLayer = new StackPane(grid, overlay);
        gameLayer.setPrefSize(FIELD, FIELD);
        gameLayer.setMinSize(FIELD, FIELD);
        gameLayer.setMaxSize(FIELD, FIELD);

        StackPane field = gameLayer;

        field.setMinSize(FIELD, FIELD);
        field.setMaxSize(FIELD, FIELD);

        StackPane boardPanel = new StackPane(field);
        boardPanel.setAlignment(Pos.CENTER);
        boardPanel.setPadding(new Insets(16));

        boardPanel.setStyle("""
        -fx-background-color: rgba(0,0,0,0.30);
        -fx-background-radius: 28;
        -fx-border-color: rgba(255,0,255,0.35);
        -fx-border-radius: 28;
        -fx-border-width: 2;
    """);

        // HUD
        VBox hudWrapper = new VBox(10);
        hudWrapper.setAlignment(Pos.CENTER);

        HBox hudTop = new HBox(25);
        hudTop.setAlignment(Pos.CENTER);

        Label levelLabel = new Label("УРОВЕНЬ " + (currentLevel + 1));
        levelLabel.setFont(Font.font("Arial Black", 20));
        levelLabel.setTextFill(Color.web("#ff66ff"));
        Button pauseBtn = createIconButton("/images/pause.png");
        pauseBtn.setOnAction(e -> togglePause());

        Button settingsBtn = createIconButton("/images/settings.png");
        settingsBtn.setOnAction(e -> {
            settingsFromGame = true;
            showSettings();
        });


        HBox rightButtons = new HBox(10, pauseBtn, settingsBtn);
        rightButtons.setAlignment(Pos.CENTER);

        scoreLabel.setFont(Font.font(18));
        movesLabel.setFont(Font.font(18));
        scoreLabel.setTextFill(Color.WHITE);
        movesLabel.setTextFill(Color.WHITE);

        hudTop.getChildren().addAll(levelLabel, scoreLabel, movesLabel, rightButtons);


        progress = new ProgressBar(0);
        progress.setPrefWidth(FIELD - 120);

        missionBox = new VBox(6);
        missionBox.setAlignment(Pos.CENTER_LEFT);
        missionBox.setPadding(new Insets(10));
        missionBox.setStyle("""
    -fx-background-color: rgba(20, 0, 40, 0.6);
    -fx-background-radius: 14;
""");
        progress.setMaxWidth(FIELD - 120);
        progress.setPrefWidth(FIELD - 120);
        VBox.setMargin(progress, new Insets(0, 40, 0, 40));
        Label missionsTitle = new Label("МИССИИ");
        missionsTitle.setFont(Font.font("Arial Black", 16));
        missionsTitle.setTextFill(Color.web("#ff66ff"));

        missionLabels.clear();
        missionBox.getChildren().clear();
        missionBox.getChildren().add(missionsTitle);

        for (Mission m : currentLevelObj.getMissions()) {
            Label ml = new Label(m.getText());
            ml.setFont(Font.font(15));
            ml.setTextFill(Color.WHITE);
            missionLabels.add(ml);
            missionBox.getChildren().add(ml);
        }

        StackPane comboHolder = new StackPane(comboLabel);
        comboHolder.setPrefHeight(40);

        hudWrapper.getChildren().addAll(hudTop, progress, missionBox, comboHolder);

        StackPane hudPanel = new StackPane(hudWrapper);
        hudPanel.setPadding(new Insets(16));


        BorderPane layout = new BorderPane();
        layout.setTop(hudPanel);
        layout.setCenter(boardPanel);

        layout.setStyle("""
        -fx-background-image: url('/images/background.png');
        -fx-background-size: cover;
        -fx-background-position: center center;
    """);

        root.getChildren().setAll(layout);
    }
    private Button createIconButton(String imagePath) {

        Image img = new Image(
                Objects.requireNonNull(
                        getClass().getResourceAsStream(imagePath)
                )
        );

        ImageView iv = new ImageView(img);
        iv.setFitWidth(26);
        iv.setFitHeight(26);
        iv.setPreserveRatio(true);

        // ⚙ анимация вращения
        RotateTransition rotate = new RotateTransition(Duration.seconds(1.2), iv);
        rotate.setByAngle(360);
        rotate.setCycleCount(Animation.INDEFINITE);
        rotate.setInterpolator(Interpolator.LINEAR);

        Button btn = new Button();
        btn.setGraphic(iv);
        btn.setPrefSize(42, 42);

        btn.setStyle("""
        -fx-background-color: rgba(255,0,255,0.15);
        -fx-background-radius: 12;
        -fx-cursor: hand;
    """);

        btn.setEffect(new DropShadow(15, Color.web("#ff00ff")));

        btn.setOnMouseEntered(e -> {
            btn.setScaleX(1.15);
            btn.setScaleY(1.15);
            rotate.play();
        });

        btn.setOnMouseExited(e -> {
            btn.setScaleX(1);
            btn.setScaleY(1);
            rotate.stop();
            iv.setRotate(0);
        });

        return btn;
    }


    private boolean paused = false;
    private StackPane pauseOverlay;
    private void togglePause() {

        if (paused) {
            DropShadow glow = new DropShadow();
            glow.setColor(Color.web("#ff00ff"));
            glow.setRadius(40);
            glow.setSpread(0.4);

            gameLayer.setEffect(glow);
            root.getChildren().remove(pauseOverlay);
            gameLayer.setEffect(null);
            inputLocked = false;
            paused = false;
            return;
        }

        paused = true;
        inputLocked = true;

        VBox panel = new VBox(20);
        panel.setAlignment(Pos.CENTER);

        panel.setStyle("""
        -fx-background-color: rgba(15,0,35,0.85);
        -fx-background-radius: 30;
        -fx-padding: 40;
    """);

        Label title = new Label("ПАУЗА");
        title.setFont(Font.font("Arial Black", 28));
        title.setTextFill(Color.web("#ff66ff"));

        Button resume = createNeonButton("ПРОДОЛЖИТЬ");
        resume.setOnAction(e -> togglePause());

        Button settings = createNeonButton("НАСТРОЙКИ");
        settings.setOnAction(e -> {
            settingsFromGame = true;
            showSettings();
        });



        Button menu = createNeonButton("В МЕНЮ");
        menu.setOnAction(e -> showMainMenu());

        panel.getChildren().addAll(title, resume, settings, menu);

        pauseOverlay = new StackPane(panel);
        pauseOverlay.setStyle("-fx-background-color: rgba(0,0,0,0.5);");

        root.getChildren().add(pauseOverlay);
    }
    private boolean settingsFromGame = false;

    private AchievementManager achievementManager = new AchievementManager();

    private void buildGridCells() {

        for (int row = 0; row < SIZE; row++) {
            for (int col = 0; col < SIZE; col++) {

                int r = row, c = col;

                StackPane cell = new StackPane();
                cell.setPrefSize(CELL, CELL);

                ImageView iv = new ImageView();
                iv.setFitWidth(ICON);
                iv.setFitHeight(ICON);
                iv.setPreserveRatio(true);

                Rectangle sel = new Rectangle(CELL - 8, CELL - 8);
                sel.setArcWidth(12);
                sel.setArcHeight(12);
                sel.setFill(Color.TRANSPARENT);
                sel.setStroke(Color.WHITE);
                sel.setStrokeWidth(3);
                sel.setVisible(false);
                sel.setMouseTransparent(true);

                cell.getChildren().addAll(iv, sel);

                cell.setOnMouseClicked(e -> handleClick(r, c));

                grid.add(cell, col, row);

                cellPanes[row][col] = cell;
                cellImages[row][col] = iv;
                selectionRects[row][col] = sel;
            }
        }
    }


    // -------------------- INPUT --------------------

    private void handleClick(int row, int col) {
        if (inputLocked) return;

        if (selectedRow == -1) {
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

        if (!areAdjacent(selectedRow, selectedCol, row, col)) {
            selectedRow = row;
            selectedCol = col;
            refreshBoard();
            return;
        }

        inputLocked = true;
        int r1 = selectedRow, c1 = selectedCol;
        int r2 = row, c2 = col;

        selectedRow = -1;
        selectedCol = -1;

        animateSwap(r1, c1, r2, c2);
    }

    private boolean areAdjacent(int r1, int c1, int r2, int c2) {
        return (Math.abs(r1 - r2) + Math.abs(c1 - c2)) == 1;
    }

    // -------------------- SWAP ANIM --------------------

    private void animateSwap(int r1, int c1, int r2, int c2) {

        ImageView flyA = makeFlyingTile(board.get(r1, c1));
        ImageView flyB = makeFlyingTile(board.get(r2, c2));

        placeAtCellCenter(flyA, r1, c1);
        placeAtCellCenter(flyB, r2, c2);

        overlay.getChildren().addAll(flyA, flyB);

        TranslateTransition ta = new TranslateTransition(SWAP_DUR, flyA);
        ta.setByX((c2 - c1) * STEP);
        ta.setByY((r2 - r1) * STEP);

        TranslateTransition tb = new TranslateTransition(SWAP_DUR, flyB);
        tb.setByX((c1 - c2) * STEP);
        tb.setByY((r1 - r2) * STEP);

        ParallelTransition pt = new ParallelTransition(ta, tb);

        pt.setOnFinished(e -> {
            overlay.getChildren().clear();

            boolean ok = board.swap(r1, c1, r2, c2);

            if (ok) {
                if (swapSound != null) swapSound.play();
                refreshBoard();
                animateCascade(0);
            } else {
                refreshBoard();
                inputLocked = false;
            }
        });

        pt.play();
    }


    // -------------------- CASCADE --------------------
    private void animateComboText(String text) {

        Label fx = new Label(text);
        fx.setFont(Font.font("Arial Black", 40));
        fx.setTextFill(Color.web("#ff00ff"));
        fx.setEffect(new DropShadow(30, Color.web("#ff00ff")));

        fx.setMouseTransparent(true);

        root.getChildren().add(fx);

        // центрирование
        fx.layoutXProperty().bind(root.widthProperty().subtract(fx.widthProperty()).divide(2));
        fx.layoutYProperty().bind(root.heightProperty().subtract(fx.heightProperty()).divide(2));

        ScaleTransition st = new ScaleTransition(Duration.millis(500), fx);
        st.setFromX(0.3);
        st.setFromY(0.3);
        st.setToX(1.3);
        st.setToY(1.3);
        st.setInterpolator(Interpolator.EASE_OUT);

        FadeTransition ft = new FadeTransition(Duration.millis(700), fx);
        ft.setFromValue(1);
        ft.setToValue(0);

        ParallelTransition pt = new ParallelTransition(st, ft);
        pt.setOnFinished(e -> root.getChildren().remove(fx));
        pt.play();
    }


    private void animateCascade(int depth) {
        Board.MatchResult result = board.findMatches();

        if (result.remove().isEmpty() && result.specialSpawns().isEmpty()) {
            comboLabel.setText("");
            refreshBoard();
            if (depth >= 2) {
                achievementManager.unlock("ULTRA_COMBO");
            }


            inputLocked = false;
            return;
        }

        // миссия “комбо”
        for (Mission m : currentLevelObj.getMissions()) m.onCombo(depth);

        double mult = comboMultiplier(depth);

        if (depth >= 2) {
            comboLabel.setText("🔥 ULTRA COMBO x" + mult);
            shakeBoard();
        } else {
            comboLabel.setText(depth <= 0 ? "" : ("COMBO x" + mult));
        }

        animateRemoval(result.remove(), () -> {
            Board.ApplyInfo info = board.applyMatchResult(result, mult);

            // миссии: удалённые тайлы + созданные спецы
            for (Mission m : currentLevelObj.getMissions()) {
                m.onTilesRemoved(info.removedCount());
                for (TileType st : info.specialsCreated()) m.onSpecialCreated(st);
            }

            // обновить текст миссий на HUD
            refreshMissionTexts();

            // VFX: если был mega-wipe
            if (info.megaLikeBigWipe()) {
                megaPulse();
            }


            animateSettleStep(() -> animateCascade(depth + 1));
        });
    }

    private void refreshMissionTexts() {
        for (int i = 0; i < currentLevelObj.getMissions().size(); i++) {
            missionLabels.get(i).setText(currentLevelObj.getMissions().get(i).getText());
        }
    }
    private void megaPulse() {

        ScaleTransition st = new ScaleTransition(Duration.millis(150), gameLayer);
        st.setToX(1.05);
        st.setToY(1.05);
        st.setAutoReverse(true);
        st.setCycleCount(2);
        st.play();

        flashScreen();
    }

    private double comboMultiplier(int depth) {
        if (depth <= 0) return 1.0;
        if (depth == 1) return 1.2;
        if (depth == 2) return 1.5;
        return 2.0;
    }

    private void animateRemoval(Set<Position> remove, Runnable onDone) {
        if (remove == null || remove.isEmpty()) { onDone.run(); return; }
        if (matchSound != null) matchSound.play();

        List<Animation> anims = new ArrayList<>();

        for (Position p : remove) {
            ImageView iv = cellImages[p.row()][p.col()];

            ScaleTransition pop = new ScaleTransition(POP_DUR, iv);
            pop.setToX(1.12);
            pop.setToY(1.12);
            pop.setAutoReverse(true);
            pop.setCycleCount(2);
            spawnParticles(p.row(), p.col());

            FadeTransition fade = new FadeTransition(FADE_DUR, iv);
            fade.setToValue(0);

            anims.add(new SequentialTransition(pop, fade));
        }

        ParallelTransition all = new ParallelTransition();
        all.getChildren().addAll(anims);

        all.setOnFinished(e -> {
            for (Position p : remove) {
                ImageView iv = cellImages[p.row()][p.col()];
                iv.setOpacity(1);
                iv.setScaleX(1);
                iv.setScaleY(1);
            }
            refreshBoard();
            onDone.run();
        });

        all.play();
    }

    // -------------------- SETTLE --------------------

    private void animateSettleStep(Runnable onDone) {
        Board.FallStep step = board.settle();

        if ((step.moves() == null || step.moves().isEmpty()) &&
                (step.spawns() == null || step.spawns().isEmpty())) {
            refreshBoard();
            onDone.run();
            return;
        }

        overlay.getChildren().clear();

        Set<Position> hidden = new HashSet<>();
        if (step.moves() != null) for (Board.FallMove m : step.moves()) hidden.add(new Position(m.fromRow(), m.col()));
        if (step.spawns() != null) for (Board.Spawn s : step.spawns()) hidden.add(new Position(s.row(), s.col()));

        for (Position p : hidden) cellImages[p.row()][p.col()].setOpacity(0);

        List<Animation> anims = new ArrayList<>();

        if (step.moves() != null) {
            for (Board.FallMove m : step.moves()) {
                ImageView fly = makeFlyingTile(m.type());
                placeAtCellCenter(fly, m.fromRow(), m.col());
                overlay.getChildren().add(fly);

                TranslateTransition tt = new TranslateTransition(FALL_DUR, fly);
                tt.setByY((m.toRow() - m.fromRow()) * STEP);
                tt.setInterpolator(Interpolator.EASE_OUT); // ✅ живее
                anims.add(tt);
            }
        }

        if (step.spawns() != null) {
            for (Board.Spawn s : step.spawns()) {
                ImageView fly = makeFlyingTile(s.type());

                double startX = cellCenterX(s.col());
                double startY = -STEP;

                fly.setLayoutX(startX);
                fly.setLayoutY(startY);

                overlay.getChildren().add(fly);

                TranslateTransition tt = new TranslateTransition(SPAWN_DUR, fly);
                tt.setToY(cellCenterY(s.row()) - startY);
                tt.setInterpolator(Interpolator.EASE_OUT);
                anims.add(tt);
            }
        }

        ParallelTransition all = new ParallelTransition();
        all.getChildren().addAll(anims);

        all.setOnFinished(e -> {
            overlay.getChildren().clear();
            for (Position p : hidden) cellImages[p.row()][p.col()].setOpacity(1);
            refreshBoard();
            onDone.run();
        });

        all.play();
    }

    private ImageView makeFlyingTile(TileType type) {
        Image img = images.get(type);
        ImageView iv = new ImageView(img);
        iv.setFitWidth(ICON);
        iv.setFitHeight(ICON);
        iv.setPreserveRatio(true);
        return iv;
    }

    private void placeAtCellCenter(ImageView node, int row, int col) {
        node.setLayoutX(cellCenterX(col));
        node.setLayoutY(cellCenterY(row));
    }

    private double cellCenterX(int col) {
        return col * STEP + (CELL - ICON) / 2.0;
    }

    private double cellCenterY(int row) {
        return row * STEP + (CELL - ICON) / 2.0;
    }


    // -------------------- VFX --------------------

    private void shakeBoard() {

        if (gameLayer == null) return;

        gameLayer.setTranslateX(0);

        TranslateTransition left = new TranslateTransition(Duration.millis(40), gameLayer);
        left.setToX(-12);

        TranslateTransition right = new TranslateTransition(Duration.millis(40), gameLayer);
        right.setToX(12);

        TranslateTransition center = new TranslateTransition(Duration.millis(40), gameLayer);
        center.setToX(0);

        new SequentialTransition(left, right, center).play();
    }



    private void flashScreen() {
        Rectangle flash = new Rectangle();
        flash.widthProperty().bind(root.widthProperty());
        flash.heightProperty().bind(root.heightProperty());
        flash.setFill(Color.rgb(255, 0, 255, 0.25));

        root.getChildren().add(flash);

        FadeTransition ft = new FadeTransition(Duration.millis(220), flash);
        ft.setFromValue(1);
        ft.setToValue(0);
        ft.setOnFinished(e -> root.getChildren().remove(flash));
        ft.play();
    }

    // -------------------- REFRESH / WIN / LOSE --------------------

    private void refreshBoard() {
        for (int r = 0; r < SIZE; r++) {
            for (int c = 0; c < SIZE; c++) {

                TileType t = board.get(r, c);
                ImageView iv = cellImages[r][c];

                iv.setOpacity(1);
                iv.setScaleX(1);
                iv.setScaleY(1);

                iv.setImage(t == null ? null : images.get(t));

                selectionRects[r][c].setVisible(r == selectedRow && c == selectedCol);
                if (board.getScore() >= 1000) {
                    achievementManager.unlock("1000_SCORE");
                }

            }
        }


        scoreLabel.setText("Очки: " + board.getScore());
        movesLabel.setText("Ходы: " + board.getMovesLeft());

        // прогресс — по миссиям: сколько выполнено
        int done = 0;
        for (Mission m : currentLevelObj.getMissions()) if (m.isCompleted()) done++;
        double p = (double) done / Math.max(1, currentLevelObj.getMissions().size());
        progress.setProgress(Math.min(p, 1.0));

        if (!inputLocked) {
            if (currentLevelObj.isCompleted()) showLevelComplete();
            else if (board.getMovesLeft() <= 0) showGameOver();
        }
    }
    private void showLevelComplete() {
        inputLocked = true;

        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setHeaderText("Уровень пройден!");
        alert.setContentText("Выбери перк перед следующим уровнем 😈");
        alert.showAndWait();

        showPerkScreen();
        SaveManager.save(
                currentLevel,
                board.getScore(),
                bgMusic.getVolume(),
                swapSound.getVolume()
        );

    }

    private void showPerkScreen() {
        // 3 перка на выбор
        List<Perk> pool = new ArrayList<>(List.of(Perk.PLUS_MOVES_3, Perk.START_BOMB, Perk.START_LINE));
        Collections.shuffle(pool);
        List<Perk> offered = pool.subList(0, 3);

        VBox box = new VBox(16);
        box.setAlignment(Pos.CENTER);
        box.setPadding(new Insets(24));
        box.setStyle("""
            -fx-background-color: rgba(0,0,0,0.55);
            -fx-background-radius: 26;
            -fx-border-color: rgba(255,0,255,0.35);
            -fx-border-width: 2;
            -fx-border-radius: 26;
        """);

        Label title = new Label("ВЫБЕРИ ПЕРК");
        title.setFont(Font.font("Arial Black", 26));
        title.setTextFill(Color.web("#ff66ff"));
        title.setStyle("-fx-effect: dropshadow(gaussian, #ff00ff, 22, 0.8, 0, 0);");

        HBox buttons = new HBox(14);
        buttons.setAlignment(Pos.CENTER);

        for (Perk perk : offered) {
            Button b = createNeonButton(perk.title);
            b.setPrefWidth(260);

            b.setOnAction(e -> {
                applyPerk(perk);

                // следующий уровень
                if (currentLevel + 1 < levels.size()) currentLevel++;
                else currentLevel = 0;

                startGame();
            });

            buttons.getChildren().add(b);
        }

        box.getChildren().addAll(title, buttons);

        StackPane screen = new StackPane(box);
        screen.setAlignment(Pos.CENTER);
        screen.setStyle("""
            -fx-background-image: url('/images/background.png');
            -fx-background-size: cover;
            -fx-background-position: center center;
        """);

        inputLocked = false;
    }

    private void applyPerk(Perk perk) {
        switch (perk) {
            case PLUS_MOVES_3 -> board.setMoves(board.getMovesLeft() + 3);
            case START_BOMB -> board.placeRandomSpecial(TileType.BOMB);
            case START_LINE -> board.placeRandomSpecial(TileType.LINE_HORIZONTAL);
        }
    }

    private void showGameOver() {
        inputLocked = true;

        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setHeaderText("Game Over");
        alert.setContentText("Попробуйте снова");
        alert.showAndWait();

        startGame();
    }

    public static void main(String[] args) {
        launch();
    }
}
