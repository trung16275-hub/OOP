package model.puppet;

import map.Direction;
import map.Room;
import map.TileType;
import map.WorldMap;
import model.creep.PuppetFaceling;
import model.pickup.FloorKeyPickup;
import model.player.Player;

import java.awt.Point;
import java.awt.Rectangle;
import java.util.*;

public final class PuppetPuzzle {
    public enum Kind { HINT, ALTAR, TERMINAL }
    public enum Submission { INCOMPLETE, MISSING_SACRIFICES, DENIED, DECOY, GRANTED }
    public record Station(Kind kind, PuppetSacrifice sacrifice, int x, int y, boolean real) {}
    private record Sample(double time, PlayerIllusion.Pose pose) {}

    private static final int TILE = Room.TILE_SIZE;
    private static final String PASSWORD = buildPassword();
    private final Room room;
    private final WorldMap map;
    private final Random random;
    private final List<Point> sealedTiles = new ArrayList<>();
    private final List<Station> stations = new ArrayList<>();
    private final List<Station> decoys = new ArrayList<>();
    private final List<PlayerIllusion> illusions = new ArrayList<>();
    private final ArrayDeque<Sample> history = new ArrayDeque<>();
    private final EnumSet<PuppetSacrifice> sacrifices = EnumSet.noneOf(PuppetSacrifice.class);
    private final List<PuppetSacrifice> strings = new ArrayList<>();
    private Station terminal;
    private MindSmiler mindSmiler;
    private boolean entered;
    private boolean completed;
    private double time;
    private double ritual;
    private double finale;
    private double messageLeft;
    private double overlayCooldown;
    private String message = "";
    private PuppetSacrifice lastSacrifice;
    private double dormantLeft;
    private double stationary;
    private double breakTimer;
    private int breaker = -1;
    private double headingX = 1;
    private double headingY;
    private double cloneLinger;

    public PuppetPuzzle(Room room, WorldMap map, Random random) {
        this.room = room;
        this.map = map;
        this.random = random;
        int[][] corners = {{14, 9}, {33, 9}, {14, 20}, {33, 20}};
        int[][] hints = {{21, 11}, {26, 11}, {21, 17}, {26, 17}};
        for (PuppetSacrifice sacrifice : PuppetSacrifice.ORDER) {
            int i = sacrifice.ordinal();
            stations.add(station(Kind.ALTAR, sacrifice, corners[i][0], corners[i][1], false));
            stations.add(station(Kind.HINT, sacrifice, hints[i][0], hints[i][1], false));
            pillar(corners[i][0], corners[i][1] - 1);
        }
        for (int[] prop : new int[][]{{18, 13}, {29, 15}, {7, 10}, {40, 19}, {20, 5}, {27, 25}}) {
            pillar(prop[0], prop[1]);
        }
        for (int x = 2; x <= 45; x++) {
            for (int y = 4; y <= 25; y++) {
                boolean core = x >= 12 && x <= 35 && y >= 7 && y <= 22;
                boolean corridor = (x >= 23 && x <= 25) || (y >= 13 && y <= 15);
                if (!core && !corridor && room.getTile(x, y) == TileType.FLOOR) {
                    sealedTiles.add(new Point(x, y));
                }
            }
        }
        setExpanded(false);
    }

    private static String buildPassword() {
        StringBuilder password = new StringBuilder();
        for (PuppetSacrifice sacrifice : PuppetSacrifice.ORDER) password.append(sacrifice.letter());
        return password.toString();
    }

    private void pillar(int x, int y) {
        room.setTile(x, y - 1, TileType.WALL);
        room.setTile(x, y, TileType.WALL);
        room.setWallTileOverride(x, y, "/floor1/tiles/wall_baseboard.png");
    }

    private Station station(Kind kind, PuppetSacrifice sacrifice, int tx, int ty, boolean real) {
        int y = ty * TILE + TILE / 2 + (kind == Kind.ALTAR ? 8 : 0);
        return new Station(kind, sacrifice, tx * TILE + TILE / 2, y, real);
    }

    public void onEntry(Direction from) {
        if (entered) return;
        entered = true;
        terminal = switch (from) {
            case NORTH -> station(Kind.TERMINAL, null, 24, 9, true);
            case SOUTH -> station(Kind.TERMINAL, null, 24, 20, true);
            case EAST -> station(Kind.TERMINAL, null, 33, 14, true);
            case WEST -> station(Kind.TERMINAL, null, 14, 14, true);
        };
        stations.add(terminal);
        room.closeDoors();
        show("GIVE ME EVERYTHING THAT MAKES YOU HUMAN.", 5);
    }

    public Station nearby(Rectangle feet) {
        if (!entered || mindSmiler != null) return null;
        Station nearest = null;
        double range = 48;
        for (Station station : stations) {
            if (completed && station.kind() == Kind.TERMINAL) continue;
            double distance = Math.hypot(station.x() - feet.getCenterX(), station.y() - feet.getCenterY());
            if (distance < range) {
                nearest = station;
                range = distance;
            }
        }
        return nearest;
    }

    public boolean canOpenOverlay() { return !locked() && overlayCooldown <= 0; }

    public void overlayClosed() {
        if (hasLiveFacelings()) overlayCooldown = 1.6;
    }

    public boolean hasLiveFacelings() {
        return room.getEnemies().stream().anyMatch(enemy -> enemy instanceof PuppetFaceling && !enemy.isDead());
    }

    public boolean accept(Station station, int choice, Player player) {
        if (completed || locked() || station == null || station.kind() != Kind.ALTAR
                || nearby(player.getMovementBounds()) != station
                || !station.sacrifice().matches(choice) || has(station.sacrifice())) return false;
        PuppetSacrifice sacrifice = station.sacrifice();
        if (sacrifice == PuppetSacrifice.MIND) {
            mindSmiler = new MindSmiler(player, random);
            return true;
        }
        sacrifices.add(sacrifice);
        strings.add(sacrifice);
        lastSacrifice = sacrifice;
        ritual = 0.9;
        show(sacrifice.message(), 3.4);
        if (sacrifice == PuppetSacrifice.LEGS) spawnFacelings(player);
        return true;
    }

    public Submission submit(Station station, String password, Player player) {
        if (completed || locked() || station == null || station.kind() != Kind.TERMINAL
                || nearby(player.getMovementBounds()) != station) return Submission.INCOMPLETE;
        if (station.real() && stage() < 4) return Submission.MISSING_SACRIFICES;
        if (password.length() != 4) return Submission.INCOMPLETE;
        if (!PASSWORD.equalsIgnoreCase(password)) return Submission.DENIED;
        if (!station.real()) return Submission.DECOY;
        finale = 3.1;
        illusions.forEach(illusion -> illusion.face(player));
        show("YOU GAVE ME EVERYTHING. NOW THERE IS NOTHING LEFT. VOID.", 3.1);
        return Submission.GRANTED;
    }

    public void removeDecoy(Station station) {
        if (decoys.remove(station)) stations.remove(station);
    }

    private void spawnFacelings(Player player) {
        dormantLeft = 3;
        breakTimer = random.nextDouble(5, 8);
        int[][] anchors = {{17, 10}, {30, 10}, {17, 19}, {30, 19}};
        for (int i = 0; i < anchors.length; i++) {
            PuppetFaceling enemy = new PuppetFaceling(i, this);
            Point spawn = null;
            for (int offset : new int[]{0, -2, 2, -3, 3}) {
                int x = (anchors[i][0] + offset) * TILE + 16;
                int y = anchors[i][1] * TILE + 16;
                Point candidate = room.findFreePosition(enemy, x - 24, y - 44, List.of());
                if (candidate == null) continue;
                double fx = candidate.x + 24;
                double fy = candidate.y + 44;
                if (Math.hypot(fx - player.getCenterX(), fy - player.getCenterY()) < 106
                        || stations.stream().anyMatch(s -> s.kind() != Kind.HINT
                            && Math.hypot(fx - s.x(), fy - s.y()) < 58)) continue;
                spawn = candidate;
                break;
            }
            if (spawn == null) throw new IllegalStateException("No Faceling spawn for quadrant " + i);
            enemy.setX(spawn.x);
            enemy.setY(spawn.y);
            room.addEnemy(enemy);
        }
    }

    private void setExpanded(boolean expanded) {
        for (Point point : sealedTiles) room.setTile(point.x, point.y, expanded ? TileType.FLOOR : TileType.WALL);
    }

    private void expand(Player player) {
        setExpanded(true);
        int[][] positions = {{5, 8}, {9, 21}, {42, 8}, {40, 23}, {32, 5}};
        int[][] clones = {{6, 7}, {8, 22}, {39, 9}, {41, 21}, {33, 6}};
        for (int i = 0; i < positions.length; i++) {
            Station station = station(Kind.TERMINAL, null, positions[i][0], positions[i][1], false);
            decoys.add(station);
            stations.add(station);
            illusions.add(new PlayerIllusion(i, new Point(clones[i][0] * TILE + 16,
                    clones[i][1] * TILE + 16), player));
        }
    }

    public void update(Player player, double delta, double dx, double dy, boolean overlay) {
        time += delta;
        messageLeft = Math.max(0, messageLeft - delta);
        if (completed) {
            cloneLinger -= delta;
            if (cloneLinger <= 0) illusions.clear();
            return;
        }
        if (finale > 0) {
            finale = Math.max(0, finale - delta);
            if (finale == 0) complete();
            return;
        }
        if (ritual > 0) {
            ritual = Math.max(0, ritual - delta);
            return;
        }
        if (overlay) return;
        overlayCooldown = Math.max(0, overlayCooldown - delta);
        boolean waking = dormantLeft > 0 && dormantLeft <= delta;
        dormantLeft = Math.max(0, dormantLeft - delta);
        if (Math.hypot(dx, dy) > 0.01) {
            double distance = Math.hypot(dx, dy);
            headingX = dx / distance;
            headingY = dy / distance;
            stationary = 0;
        } else if (waking) stationary = 0;
        else stationary += delta;
        if (facelingsAwake()) {
            breakTimer -= delta;
            if (breakTimer <= 0) {
                List<Integer> live = room.getEnemies().stream()
                        .filter(e -> e instanceof PuppetFaceling && !e.isDead())
                        .map(e -> ((PuppetFaceling) e).role()).toList();
                breaker = live.isEmpty() ? -1 : live.get(random.nextInt(live.size()));
                breakTimer = random.nextDouble(5, 8);
            }
        }
        if (!illusions.isEmpty()) {
            history.addLast(new Sample(time, PlayerIllusion.Pose.from(player)));
            while (history.size() > 1 && history.peekFirst().time() < time - 2) history.removeFirst();
            Sample oldest = history.peekFirst();
            PlayerIllusion.Pose replay = oldest.time() <= time - 1.9 ? oldest.pose() : null;
            for (PlayerIllusion illusion : illusions) illusion.update(room, player, replay, decoys, delta, random);
        }
    }

    public MindSmiler mindSmiler() { return mindSmiler; }

    public void updateMind(Player player, double delta, double dx, double dy, boolean dash, boolean interact) {
        mindSmiler.update(player, delta, dx, dy, dash, interact, has(PuppetSacrifice.LEGS));
        if (mindSmiler.phase() == MindSmiler.Phase.DONE) {
            mindSmiler = null;
            sacrifices.add(PuppetSacrifice.MIND);
            strings.add(PuppetSacrifice.MIND);
            lastSacrifice = PuppetSacrifice.MIND;
            expand(player);
            show("COMPLETED\nANSWER: " + reviewAnswer(PuppetSacrifice.MIND), 3.4);
        }
    }

    private void complete() {
        completed = true;
        sacrifices.clear();
        strings.clear();
        stations.removeAll(decoys);
        decoys.clear();
        room.getEnemies().removeIf(PuppetFaceling.class::isInstance);
        history.clear();
        setExpanded(false); // Submission requires standing in the original core at the real terminal.
        illusions.removeIf(illusion -> {
            var pose = illusion.pose();
            return room.checkCollision(new Rectangle((int) pose.x() + 15, (int) pose.y() + 20, 30, 40));
        });
        cloneLinger = 2;
        room.getPickups().add(new FloorKeyPickup(24 * TILE - 12, 14 * TILE - 8, map));
        room.setCleared(true);
        room.openDoors();
        show("YOU ARE FREE.", 3.5);
    }

    private void show(String text, double seconds) {
        message = text;
        messageLeft = seconds;
    }

    public void notifyHands() { show("YOUR HANDS ARE NOT YOURS.", 1.6); }
    public boolean locked() { return ritual > 0 || finale > 0 || mindSmiler != null; }
    public boolean has(PuppetSacrifice sacrifice) { return sacrifices.contains(sacrifice); }
    public boolean facelingsAwake() { return has(PuppetSacrifice.LEGS) && dormantLeft == 0 && !locked(); }
    public boolean canPursue(int role) { return stationary < 0.55 || role == breaker && breakTimer > 3.7; }
    public boolean completed() { return completed; }
    public boolean entered() { return entered; }
    public int stage() { return sacrifices.size(); }

    public int wearStage() { return stage() - (has(PuppetSacrifice.EYES) ? 1 : 0); }

    public boolean hasResult(PuppetSacrifice sacrifice) { return completed || has(sacrifice); }

    public String reviewAnswer(PuppetSacrifice sacrifice) {
        if (!hasResult(sacrifice)) return "";
        if (sacrifice != PuppetSacrifice.EYES && hasResult(PuppetSacrifice.EYES)) return "??????";
        return sacrifice.answer().toUpperCase(Locale.ROOT);
    }
    public double headingX() { return headingX; }
    public double headingY() { return headingY; }
    public double time() { return time; }
    public double ritual() { return ritual; }
    public double finale() { return finale; }
    public PuppetSacrifice lastSacrifice() { return lastSacrifice; }
    public String message() { return messageLeft > 0 ? message : ""; }
    public List<Station> stations() { return Collections.unmodifiableList(stations); }
    public List<PlayerIllusion> illusions() { return Collections.unmodifiableList(illusions); }
    public List<PuppetSacrifice> strings() { return Collections.unmodifiableList(strings); }
}
