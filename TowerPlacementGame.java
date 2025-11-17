import javafx.animation.AnimationTimer;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Button;
import javafx.scene.image.Image;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.paint.Color;
import javafx.stage.Stage;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public class TowerPlacementGame extends Application {

    enum TowerType { MAGMA, ESCARCHA }
    enum EnemyType { FIRE, ICE }

    static class Tower {
        double x, y;
        TowerType type;
        double range = 150;
        double fireRate = 500_000_000;
        long lastShot = 0;
        long creationTime = System.nanoTime();

        Tower(double x, double y, TowerType type) {
            this.x = x;
            this.y = y;
            this.type = type;
        }
    }

    static class PlayerBase {
        double x, y;
        double maxHP = 1500;
        double hp = 1500;
        boolean destroyed = false;
        long respawnTime = 0;
        double respawnAlpha = 1.0;

        PlayerBase(double x, double y) {
            this.x = x;
            this.y = y;
        }
    }

    static class Enemy {
        double x, y;
        double speed;
        EnemyType type;
        double maxHP;
        double hp;
        Image sprite;

        Enemy(double x, double y, double speed, EnemyType type, double hp, Image sprite) {
            this.x = x;
            this.y = y;
            this.speed = speed;
            this.type = type;
            this.maxHP = hp;
            this.hp = hp;
            this.sprite = sprite;
        }
    }

    static class CentralTower {
        double x, y;
        double maxHP = 2000;
        double hp = 2000;
        EnemyType type;

        CentralTower(double x, double y, EnemyType type) {
            this.x = x;
            this.y = y;
            this.type = type;
        }

        boolean isDestroyed() { return hp <= 0; }
    }

    static class Bullet {
        double x, y;
        Enemy target;
        double speed = 5;
        TowerType type;

        Bullet(double x, double y, Enemy target, TowerType type) {
            this.x = x;
            this.y = y;
            this.target = target;
            this.type = type;
        }
    }

    private final List<Tower> towers = new ArrayList<>();
    private final List<Enemy> enemies = new ArrayList<>();
    private final List<Bullet> bullets = new ArrayList<>();

    private TowerType selectedTower = TowerType.MAGMA;

    private static final int WIDTH = 800;
    private static final int HEIGHT = 600;
    private static final double MIN_DISTANCE = 50;

    private PlayerBase playerBase = new PlayerBase(WIDTH / 2, HEIGHT / 2);

    private Image fireSprite;
    private Image iceSprite;

    private CentralTower fireTower = new CentralTower(150, HEIGHT / 2, EnemyType.FIRE);
    private CentralTower iceTower = new CentralTower(WIDTH - 150, HEIGHT / 2, EnemyType.ICE);

    @Override
    public void start(Stage stage) {

        Canvas canvas = new Canvas(WIDTH, HEIGHT);
        GraphicsContext gc = canvas.getGraphicsContext2D();

        fireSprite = new Image("assets/fire_knight.png");
        iceSprite = new Image("assets/ice_knight.png");

        Button btnMagma = new Button("Torre de Magma");
        Button btnEscarcha = new Button("Torre de Escarcha");

        btnMagma.setOnAction(e -> selectedTower = TowerType.MAGMA);
        btnEscarcha.setOnAction(e -> selectedTower = TowerType.ESCARCHA);

        HBox menu = new HBox(10, btnMagma, btnEscarcha);
        menu.setPadding(new Insets(10));

        BorderPane root = new BorderPane();
        root.setTop(menu);
        root.setCenter(canvas);

        setupClicks(canvas);

        new AnimationTimer() {
            long lastSpawn = 0;

            @Override
            public void handle(long now) {

                if (now - lastSpawn > 1_500_000_000) {
                    spawnEnemy(fireTower);
                    spawnEnemy(iceTower);
                    lastSpawn = now;
                }

                updatePlayer(now);
                updateEnemies();
                updateTowers(now);
                updateBullets();
                draw(gc);
            }

        }.start();

        stage.setScene(new Scene(root));
        stage.setTitle("Batalla – Fuego vs Hielo vs Tú");
        stage.show();
    }

    private void setupClicks(Canvas canvas) {
        canvas.addEventHandler(MouseEvent.MOUSE_CLICKED, e -> {
            if (!playerBase.destroyed && canPlaceTower(e.getX(), e.getY())) {
                towers.add(new Tower(e.getX(), e.getY(), selectedTower));
            }
        });
    }

    private boolean canPlaceTower(double x, double y) {
        if (x > 200 && x < 600 && y > 250 && y < 350) return false;

        for (Tower t : towers) {
            if (Math.hypot(t.x - x, t.y - y) < MIN_DISTANCE) return false;
        }

        return true;
    }

    private void spawnEnemy(CentralTower spawn) {
        if (spawn.type == EnemyType.FIRE) {
            enemies.add(new Enemy(spawn.x, spawn.y, 1.3, EnemyType.FIRE, 200, fireSprite));
        } else {
            enemies.add(new Enemy(spawn.x, spawn.y, 1.1, EnemyType.ICE, 180, iceSprite));
        }
    }

    private void updatePlayer(long now) {
        if (playerBase.destroyed) {
            if (now >= playerBase.respawnTime) {
                playerBase.destroyed = false;
                playerBase.hp = playerBase.maxHP;
                playerBase.respawnAlpha = 0;
            }
            return;
        }

        if (playerBase.respawnAlpha < 1.0) {
            playerBase.respawnAlpha += 0.02;
        }
    }

    private void updateEnemies() {
        Iterator<Enemy> it = enemies.iterator();

        while (it.hasNext()) {
            Enemy e = it.next();

            CentralTower targetTower = (e.type == EnemyType.FIRE) ? iceTower : fireTower;

            if (!targetTower.isDestroyed()) {

                double dx = targetTower.x - e.x;
                double dy = targetTower.y - e.y;
                double dist = Math.hypot(dx, dy);

                e.x += (dx / dist) * e.speed;
                e.y += (dy / dist) * e.speed;

                if (dist < 40) {
                    targetTower.hp -= 20;
                    it.remove();
                }

            } else {

                double dx = playerBase.x - e.x;
                double dy = playerBase.y - e.y;
                double dist = Math.hypot(dx, dy);

                e.x += (dx / dist) * e.speed;
                e.y += (dy / dist) * e.speed;

                if (dist < 40) {
                    playerBase.hp -= 25;
                    it.remove();
                }
            }
        }
    }

    private void updateTowers(long now) {

        towers.removeIf(t -> (now - t.creationTime) > 30_000_000_000L);

        for (Tower t : towers) {
            for (Enemy e : enemies) {
                double dist = Math.hypot(t.x - e.x, t.y - e.y);

                if (dist <= t.range && now - t.lastShot >= t.fireRate) {
                    bullets.add(new Bullet(t.x, t.y, e, t.type));
                    t.lastShot = now;
                    break;
                }
            }
        }
    }

    private void updateBullets() {

        Iterator<Bullet> it = bullets.iterator();

        while (it.hasNext()) {
            Bullet b = it.next();

            if (b.target == null || !enemies.contains(b.target)) {
                it.remove();
                continue;
            }

            double dx = b.target.x - b.x;
            double dy = b.target.y - b.y;
            double dist = Math.hypot(dx, dy);

            if (dist < 5) {
                if (b.type == TowerType.MAGMA) b.target.hp -= 60;
                else b.target.hp -= 30;

                if (b.target.hp <= 0) enemies.remove(b.target);

                it.remove();
                continue;
            }

            b.x += (dx / dist) * b.speed;
            b.y += (dy / dist) * b.speed;
        }
    }

    private void draw(GraphicsContext gc) {
        drawField(gc);
        drawCentralTowers(gc);
        drawPlayer(gc);
        drawEnemies(gc);
        drawTowers(gc);
        drawBullets(gc);
    }

    private void drawCentralTowers(GraphicsContext gc) {

        if (!fireTower.isDestroyed()) {
            gc.setFill(Color.ORANGE);
            gc.fillRect(fireTower.x - 25, fireTower.y - 50, 50, 100);

            gc.setFill(Color.RED);
            gc.fillRect(fireTower.x - 30, fireTower.y - 60, 60, 7);

            gc.setFill(Color.LIME);
            gc.fillRect(fireTower.x - 30, fireTower.y - 60,
                    60 * (fireTower.hp / fireTower.maxHP), 7);
        }

        if (!iceTower.isDestroyed()) {
            gc.setFill(Color.CYAN);
            gc.fillRect(iceTower.x - 25, iceTower.y - 50, 50, 100);

            gc.setFill(Color.RED);
            gc.fillRect(iceTower.x - 30, iceTower.y - 60, 60, 7);

            gc.setFill(Color.LIME);
            gc.fillRect(iceTower.x - 30, iceTower.y - 60,
                    60 * (iceTower.hp / iceTower.maxHP), 7);
        }
    }

    private void drawPlayer(GraphicsContext gc) {
        if (playerBase.destroyed) return;

        gc.setGlobalAlpha(playerBase.respawnAlpha);
        gc.setFill(Color.GOLD);
        gc.fillOval(playerBase.x - 35, playerBase.y - 35, 70, 70);

        gc.setGlobalAlpha(1.0);

        gc.setFill(Color.RED);
        gc.fillRect(playerBase.x - 40, playerBase.y - 50, 80, 7);

        gc.setFill(Color.LIMEGREEN);
        gc.fillRect(playerBase.x - 40, playerBase.y - 50,
                80 * (playerBase.hp / playerBase.maxHP), 7);
    }

    private void drawEnemies(GraphicsContext gc) {
        for (Enemy e : enemies) {
            if (e.sprite != null) {
                gc.drawImage(e.sprite, e.x - 24, e.y - 24, 48, 48);
            } else {
                gc.setFill(Color.RED);
                gc.fillOval(e.x - 15, e.y - 15, 30, 30);
            }

            gc.setFill(Color.RED);
            gc.fillRect(e.x - 20, e.y - 25, 40, 5);

            gc.setFill(Color.LIMEGREEN);
            gc.fillRect(e.x - 20, e.y - 25, 40 * (e.hp / e.maxHP), 5);
        }
    }

    private void drawTowers(GraphicsContext gc) {
        for (Tower t : towers) {
            if (t.type == TowerType.MAGMA) gc.setFill(Color.ORANGE);
            else gc.setFill(Color.CYAN);

            gc.fillOval(t.x - 20, t.y - 20, 40, 40);
        }
    }

    private void drawBullets(GraphicsContext gc) {
        gc.setFill(Color.BLACK);
        for (Bullet b : bullets) {
            gc.fillOval(b.x - 4, b.y - 4, 8, 8);
        }
    }

    private void drawField(GraphicsContext gc) {
        gc.setFill(Color.LIGHTGREEN);
        gc.fillRect(0, 0, WIDTH, HEIGHT);

        gc.setFill(Color.DARKGRAY);
        gc.fillRect(200, 250, 400, 100);
    }

    public static void main(String[] args) {
        launch(args);
    }
}
