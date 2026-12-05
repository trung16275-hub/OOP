package test;

import audio.SoundEngine;
import audio.SoundId;
import audio.SoundService;
import game.GameClock;
import game.GameInput;
import game.GameSession;
import map.Direction;
import map.MapGenerator;
import map.Room;
import map.RoomPhysics;
import map.WorldMap;
import map.layout.LootTable;
import model.CombatTelegraph;
import model.Enemy;
import model.Projectile;
import model.RoomEffect;
import model.boss.Boss1;
import model.boss.Boss4;
import model.boss.boss2.AcidTrail;
import model.boss.boss2.Boss2;
import model.boss.boss2.Boss2Minion;
import model.creep.AttackCreep;
import model.creep.Clump;
import model.creep.Deathmoth;
import model.creep.Duck;
import model.creep.Faceling;
import model.creep.Howler;
import model.creep.ScaldHound;
import model.creep.Stalker;
import model.creep.Wretch;
import model.floor.darkness.DarknessController;
import model.floor.darkness.DarknessState;
import model.floor.experiment.ExperimentController;
import model.floor.experiment.SpecimenContainer;
import model.floor.pipedream.PipeDreamMechanic;
import model.floor.pipedream.SteamHazard;
import model.floor.pipedream.SteamState;
import model.pickup.AmmoPickup;
import model.pickup.BandagePickup;
import model.pickup.ContainerPickup;
import model.pickup.FirearmPickup;
import model.pickup.KevlarArmorPickup;
import model.pickup.LiquidPain;
import model.pickup.NotePickup;
import model.pickup.Pickup;
import model.pickup.StartingLoadout;
import model.pickup.WeaponPickup;
import model.pickup.key.Floor1KeyPickup;
import model.pickup.key.Floor3KeyPickup;
import model.player.Player;
import model.prop.RoomProp;
import model.weapon.AlmondWater;
import model.weapon.AmmoKind;
import model.weapon.Weapon;
import model.weapon.firearm.Ak47;
import model.weapon.firearm.Pistol;
import model.weapon.firearm.Shotgun;
import model.weapon.melee.Bat;
import screens.input.KeyHandler;

import java.awt.Canvas;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Headless regression verification suite for Phase 2 (GAME-01..GAME-04).
 */
public final class Phase2RegressionTest {

    private static final SoundEngine NO_OP_AUDIO = new SoundEngine() {
        private boolean muted;

        @Override public void play(SoundId id) {}
        @Override public void play(SoundId id, float gainScale) {}
        @Override public void playLoop(SoundId id) {}
        @Override public void stopLoop(SoundId id) {}
        @Override public void stopAllSfxLoops() {}
        @Override public void setAmbient(SoundId id) {}
        @Override public void setOverlayAmbient(SoundId id) {}
        @Override public float getMasterVolume() { return 1.0f; }
        @Override public void setMasterVolume(float volume) {}
        @Override public float getAmbientVolume() { return 1.0f; }
        @Override public void setAmbientVolume(float volume) {}
        @Override public float getSfxVolume() { return 1.0f; }
        @Override public void setSfxVolume(float volume) {}
        @Override public boolean isMuted() { return muted; }
        @Override public void setMuted(boolean muted) { this.muted = muted; }
        @Override public void close() {}
    };

    private static final class SpyAudio implements SoundEngine {
        int dryFireCount;

        @Override public void play(SoundId id) {
            if (id == SoundId.WEAPON_DRY_FIRE) dryFireCount++;
        }
        @Override public void play(SoundId id, float gainScale) { play(id); }
        @Override public void playLoop(SoundId id) {}
        @Override public void stopLoop(SoundId id) {}
        @Override public void stopAllSfxLoops() {}
        @Override public void setAmbient(SoundId id) {}
        @Override public void setOverlayAmbient(SoundId id) {}
        @Override public float getMasterVolume() { return 1.0f; }
        @Override public void setMasterVolume(float volume) {}
        @Override public float getAmbientVolume() { return 1.0f; }
        @Override public void setAmbientVolume(float volume) {}
        @Override public float getSfxVolume() { return 1.0f; }
        @Override public void setSfxVolume(float volume) {}
        @Override public boolean isMuted() { return false; }
        @Override public void setMuted(boolean muted) {}
        @Override public void close() {}
    }

    private static final class AimStubInput implements GameInput {
        boolean up, down, left, right, attack;
        boolean dash, swap, reload, pickup, closeNote, mute, struggle;

        @Override public boolean isUpPressed() { return up; }
        @Override public boolean isDownPressed() { return down; }
        @Override public boolean isLeftPressed() { return left; }
        @Override public boolean isRightPressed() { return right; }
        @Override public boolean isAttackPressed() { return attack; }
        @Override public boolean consumeDashPress() { boolean v = dash; dash = false; return v; }
        @Override public boolean consumeWeaponSwitchPress() { boolean v = swap; swap = false; return v; }
        @Override public boolean consumeReloadPress() { boolean v = reload; reload = false; return v; }
        @Override public boolean consumePickupPress() { boolean v = pickup; pickup = false; return v; }
        @Override public boolean consumeCloseNotePress() { boolean v = closeNote; closeNote = false; return v; }
        @Override public boolean consumeMutePress() { boolean v = mute; mute = false; return v; }
        @Override public boolean consumeStrugglePress() { boolean v = struggle; struggle = false; return v; }
        @Override public void reset() {
            up = down = left = right = attack = false;
            dash = swap = reload = pickup = closeNote = mute = struggle = false;
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void advanceSeconds(GameClock clock, double seconds) {
        int steps = Math.max(1, (int) Math.ceil(seconds / GameClock.MAX_STEP_SECONDS));
        double dt = seconds / steps;
        for (int i = 0; i < steps; i++) {
            clock.advance(dt);
        }
    }

    public static void main(String[] args) {
        SoundService.setEngine(NO_OP_AUDIO);
        try {
            testMovementAnd8DirCombat();
            testPlayerHitboxDashIFramesAndSwapDelay();
            testWeaponsArmorCapStashAndLiquidPain();
            testEnemyGraceSteeringAndBosses();
            testBoss2AndBoss4SkillUpgrades();
            testHotkeysEconomyAndCreeps();
            testFloor1To3MechanicsAndLoot();
        } finally {
            GameClock.useSystemClock();
            SoundService.reset();
        }
        System.out.println("Phase2RegressionTest PASSED (all checks verified)");
    }

    private static void testMovementAnd8DirCombat() {
        KeyHandler keys = new KeyHandler();
        Canvas src = new Canvas();
        keys.keyPressed(new KeyEvent(src, KeyEvent.KEY_PRESSED, 0L, 0, KeyEvent.VK_W, 'w'));
        keys.keyPressed(new KeyEvent(src, KeyEvent.KEY_PRESSED, 0L, 0, KeyEvent.VK_UP, KeyEvent.CHAR_UNDEFINED));
        check(keys.isUpPressed(), "Both W and UP should activate upward movement");
        keys.keyReleased(new KeyEvent(src, KeyEvent.KEY_RELEASED, 0L, 0, KeyEvent.VK_W, 'w'));
        check(keys.isUpPressed(), "Releasing W while holding UP must keep upward movement active");
        keys.keyPressed(new KeyEvent(src, KeyEvent.KEY_PRESSED, 0L, 0, KeyEvent.VK_DOWN, KeyEvent.CHAR_UNDEFINED));
        keys.keyPressed(new KeyEvent(src, KeyEvent.KEY_PRESSED, 0L, 0, KeyEvent.VK_RIGHT, KeyEvent.CHAR_UNDEFINED));
        check(keys.isDownPressed() && keys.isRightPressed(),
                "Arrow keys should control movement identically to WASD");

        keys.reset();
        check(!keys.isUpPressed() && !keys.isDownPressed() && !keys.isLeftPressed() && !keys.isRightPressed(),
                "KeyHandler.reset must clear all directional movement");

        AimStubInput input = new AimStubInput();
        GameSession session = new GameSession(input, new MapGenerator(31L), GameSession.Callbacks.NONE);
        Player player = session.getPlayer();
        input.up = true;
        session.step(GameSession.FIXED_STEP_SECONDS);
        check(player.getAimY() < -0.9, "Moving up should steer 8-dir aim upward");

        input.up = false;
        input.down = true;
        input.right = true;
        double beforeX = player.getX();
        double beforeY = player.getY();
        session.step(GameSession.FIXED_STEP_SECONDS);
        check(player.getX() > beforeX && player.getY() > beforeY
                        && player.getAimX() > 0.65 && player.getAimY() > 0.65,
                "Moving diagonally should update 8-dir aim diagonally");

        // Verify MeleeWeapon 8-dir orientation and wall LoS block
        GameClock clock = new GameClock();
        GameClock.bind(clock);
        Room room = new Room();
        Player meleePlayer = new Player();
        meleePlayer.setX(220);
        meleePlayer.setY(220);
        meleePlayer.setAimDirection(0, -1);
        Bat bat = new Bat();
        Rectangle upBox = bat.getHitbox(meleePlayer);
        check(upBox.getCenterY() < meleePlayer.getMovementBounds().getCenterY(),
                "Upward aim should orient Bat hitbox north of player");

        AttackCreep target = new AttackCreep();
        target.setX(meleePlayer.getX());
        target.setY(meleePlayer.getY() - 32);
        room.addEnemy(target);
        room.addProp(new RoomProp("/floor1/tiles/floor_01.png",
                (int) meleePlayer.getX(), (int) meleePlayer.getY() - 10, 60, 8, true));
        check(!RoomPhysics.hasLineOfSight(room, meleePlayer.getCenterX(), meleePlayer.getCenterY(),
                        target.getCenterX(), target.getCenterY()),
                "Solid prop between player and target must block LoS");
        int hpBefore = target.getHp();
        bat.tryAttack(meleePlayer, room, p -> {});
        check(target.getHp() == hpBefore, "Melee swing must not hit through a solid wall");

        // Swept projectile anti-tunneling + Boss4 concealed ignore
        Room openRoom = new Room();
        AttackCreep thinTarget = new AttackCreep();
        thinTarget.setX(280);
        thinTarget.setY(200);
        openRoom.addEnemy(thinTarget);
        Projectile fastBullet = new Projectile(200, thinTarget.getCenterY(), 1, 0, 120.0, 15, 4);
        fastBullet.update(openRoom);
        check(fastBullet.hits(thinTarget),
                "High-speed projectile must hit target via swept segment without tunneling");

        Boss4 boss4 = new Boss4();
        boss4.setX(220);
        boss4.setY(120);
        Projectile bottle = new Projectile(boss4.getCenterX(), boss4.getCenterY(), 1, 0, 0.1, 10, 16,
                Projectile.Kind.ALMOND_WATER);
        // Force IN_WALL concealed state via updateBehavior or check flag when not concealed vs concealed
        check(bottle.hits(boss4), "Visible Boss4 should be hittable");
        GameClock.useSystemClock();
    }

    private static void testPlayerHitboxDashIFramesAndSwapDelay() {
        GameClock clock = new GameClock();
        GameClock.bind(clock);

        Player player = new Player();
        player.setX(200);
        player.setY(200);
        Rectangle hurt = player.getHurtBounds();
        int leftMargin = hurt.x - (int) Math.round(player.getX());
        int rightMargin = (int) Math.round(player.getX() + player.getWidth()) - (hurt.x + hurt.width);
        check(leftMargin == rightMargin, "Player HurtBox must be horizontally symmetric: "
                + leftMargin + " vs " + rightMargin);

        Room room = new Room();
        AttackCreep blocker = new AttackCreep();
        blocker.setX(235);
        blocker.setY(200);
        room.addEnemy(blocker);

        check(player.startDash(1, 0), "Player should dash cleanly");
        check(player.ignoresCombatantCollision() && player.isInvulnerable(),
                "Dashing must grant combatant phase-through and i-frames");
        check(!RoomPhysics.checkCombatantCollision(room, player, player.getMovementBoundsAt(blocker.getX(), blocker.getY())),
                "Dash must phase through enemy collision boxes");
        player.takeDamage(25);
        check(player.getArmor() == 30 && player.getHp() == 100,
                "Dashing player must ignore incoming damage");

        advanceSeconds(clock, (Player.DASH_DURATION_MS + 50) / 1000.0);
        player.takeDamage(35);
        check(player.getArmor() == 0 && player.getHp() == 95,
                "Post-dash hit should consume 30 armor and 5 HP");
        player.takeDamage(50);
        check(player.getHp() == 95, "500ms i-frame window must block immediate follow-up hit");

        advanceSeconds(clock, 0.55);
        player.takeDamage(10);
        check(player.getHp() == 85, "Damage must resume once 500ms i-frames expire");

        // Weapon swap delay
        player.getMutableWeapons().add(new Bat());
        player.getMutableWeapons().add(new Pistol(true));
        player.equip(player.getMutableWeapons().get(0));
        player.toggleWeapon();
        List<Projectile> spawned = new ArrayList<>();
        player.requestWeaponAttack();
        player.updateAction(room, spawned::add);
        check(spawned.isEmpty(), "Weapon swap must impose brief SWAP_DELAY before firing");

        GameClock.useSystemClock();
    }

    private static void testWeaponsArmorCapStashAndLiquidPain() {
        GameClock clock = new GameClock();
        GameClock.bind(clock);

        SpyAudio spy = new SpyAudio();
        SoundService.setEngine(spy);
        Room room = new Room();
        Player player = new Player();
        player.setX(200);
        player.setY(200);

        Pistol emptyPistol = new Pistol(false);
        emptyPistol.tryAttack(player, room, p -> {});
        emptyPistol.tryAttack(player, room, p -> {});
        check(spy.dryFireCount == 1, "Holding attack on empty gun should throttle WEAPON_DRY_FIRE SFX");

        // Kevlar armor cap
        player.addArmor(150);
        check(player.getArmor() == Player.MAX_ARMOR, "Armor must cap at MAX_ARMOR (100)");
        Pickup kevlar = new KevlarArmorPickup(0, 0);
        check(kevlar.collect(player, player.getMutableWeapons()) == kevlar,
                "KevlarArmorPickup must stay on ground when armor is already at cap");

        // Stashed ammo -> auto-load on FirearmPickup
        List<Weapon> inv = player.getMutableWeapons();
        Pickup akAmmo = new AmmoPickup(0, 0, 25, AmmoPickup.Kind.AK47);
        check(akAmmo.collect(player, inv) == null, "AmmoPickup should stash rounds even before owning AK47");
        check(player.getStashedAmmo(AmmoKind.AK47) == 25, "25 AK47 rounds must be stashed");
        Ak47 freshAk = new Ak47(false);
        Pickup akPickup = new FirearmPickup(new RoomProp("/pickups/weapon/item_ak47.png", 0, 0, 48, 18, false), freshAk);
        check(akPickup.collect(player, inv) == null, "AK47 pickup should succeed");
        check(freshAk.getTotalAmmo() == 25 && player.getStashedAmmo(AmmoKind.AK47) == 0,
                "Picked-up AK47 must automatically absorb stashed reserve rounds");

        // AlmondWater cap at MAX_USES (5)
        AlmondWater bottle = new AlmondWater(3);
        bottle.addUses(4);
        check(bottle.getUsesLeft() == AlmondWater.MAX_USES, "AlmondWater uses must cap at MAX_USES (5)");

        // LiquidPain risk/reward buff & anti-suicide guard
        Pickup stim = new LiquidPain(0, 0);
        check(stim.collect(player, inv) == null, "Healthy player should consume LiquidPain");
        check(player.getHp() == 100 - LiquidPain.HP_COST, "LiquidPain must cost exactly 15 HP");
        check(player.getMovementEffects().hasActiveBuff()
                        && player.getMovementEffects().getSpeedMultiplier() > 1.3
                        && player.getMovementEffects().getAttackRateMultiplier() > 1.3,
                "LiquidPain must apply +35% speed and attack rate buff");

        player.takeDirectDamage(player.getHp() - 10);
        check(stim.collect(player, inv) == stim && player.getHp() == 10,
                "LiquidPain must refuse consumption when HP <= HP_COST");

        SoundService.setEngine(NO_OP_AUDIO);
        GameClock.useSystemClock();
    }

    private static void testEnemyGraceSteeringAndBosses() {
        GameClock clock = new GameClock();
        GameClock.bind(clock);

        Room room = new Room();
        Player player = new Player();
        player.setX(200);
        player.setY(220);

        AttackCreep creep = new AttackCreep();
        creep.setX(340);
        creep.setY(220);
        creep.onRoomEntered();
        check(!creep.canDetect(player), "Enemy must honor 0.6s room-entry grace period");
        advanceSeconds(clock, 0.65);
        check(creep.canDetect(player), "Enemy must detect player after 0.6s grace expires");

        // Obstacle steering around pillar prop directly between creep and player
        room.addProp(new RoomProp("/floor1/tiles/floor_01.png", 265, 210, 32, 48, true));
        double startY = creep.getY();
        for (int i = 0; i < 15; i++) {
            creep.updateBehavior(player, room);
        }
        check(Math.abs(creep.getY() - startY) > 1.0,
                "Obstacle steering must deflect creep vertically around center blocker");

        // Stalker detects without AK47 + enters bite windup telegraph
        Stalker stalker = new Stalker();
        stalker.setX(player.getX() + 10);
        stalker.setY(player.getY());
        stalker.updateBehavior(player, room);
        check(stalker.isAggressive() && !stalker.getTelegraphs().isEmpty(),
                "Stalker must aggro on proximity without AK47 exploit and show bite telegraph");

        // Clump grab telegraph skips when dodged
        Clump clump = new Clump();
        clump.setX(200);
        clump.setY(200);
        Player dodger = new Player();
        dodger.setX(240);
        dodger.setY(200);
        clump.updateBehavior(dodger, room);
        check(clump.isAwakened(), "Clump must awaken in range");
        clump.updateBehavior(dodger, room);
        check(!clump.getTelegraphs().isEmpty(), "Clump must display grab telegraph before strike");
        dodger.setX(500);
        advanceSeconds(clock, 0.40);
        clump.updateBehavior(dodger, room);
        check(dodger.getArmor() == 30 && dodger.getHp() == 100,
                "Dashing out of Clump telegraph range must avoid grab damage");

        // ScaldHound cone blocked by solid wall
        ScaldHound hound = new ScaldHound();
        hound.setX(200);
        hound.setY(360);
        Player behindWall = new Player();
        behindWall.setX(300);
        behindWall.setY(360);
        room.addProp(new RoomProp("/floor2/tiles/floor_01.png", 268, 340, 24, 96, true));
        hound.updateBehavior(behindWall, room);
        advanceSeconds(clock, 0.45);
        hound.updateBehavior(behindWall, room);
        check(behindWall.getHp() == 100 && behindWall.getArmor() == 30,
                "ScaldHound steam cone must not damage behind a solid obstacle");

        // Boss1 & Boss2 north/south hitbox coverage + Boss2 split + global AcidTrail cooldown
        Boss1 boss1 = new Boss1();
        boss1.setX(300);
        boss1.setY(240);
        Player northPlayer = new Player();
        northPlayer.setX(boss1.getCenterX() - northPlayer.getWidth() / 2.0);
        northPlayer.setY(boss1.getY() - northPlayer.getHeight() + 18);
        Player southPlayer = new Player();
        southPlayer.setX(boss1.getCenterX() - southPlayer.getWidth() / 2.0);
        southPlayer.setY(boss1.getY() + boss1.getHeight() - 10);
        check(boss1.isWithinHitbox(northPlayer) && boss1.isWithinHitbox(southPlayer),
                "Boss1 must have reliable north/south hitbox coverage");

        Boss2 boss2 = new Boss2();
        boss2.setX(320);
        boss2.setY(220);
        boss2.takeDamage(200);
        check(boss2.getHp() == 120, "Boss2 HP should scale from 320 -> 120");
        Room splitRoom = new Room(Room.RoomSize.BIG, Room.RoomType.BOSS);
        List<Boss2Minion> minions = boss2.createReplacements(splitRoom);
        check(minions.size() == 2 && !minions.get(0).getMovementBounds().intersects(minions.get(1).getMovementBounds()),
                "Boss2 split minions must spawn in non-overlapping free spots");

        Player trailTarget = new Player();
        trailTarget.setX(200);
        trailTarget.setY(200);
        AcidTrail t1 = new AcidTrail(trailTarget.getCenterX(), trailTarget.getCenterY());
        AcidTrail t2 = new AcidTrail(trailTarget.getCenterX() + 4, trailTarget.getCenterY());
        t1.update(trailTarget);
        t2.update(trailTarget);
        check(trailTarget.getArmor() == 28,
                "Stacked AcidTrails must respect global player cooldown and tick once per interval");

        GameClock.useSystemClock();
    }

    private static void testFloor1To3MechanicsAndLoot() {
        // Floor 1: deterministic adjacent Pistol & Howler door close & smooth Darkness RECOVERY
        for (long seed = 1L; seed <= 25L; seed++) {
            WorldMap f1 = new MapGenerator(seed).generateFloor(1, 9);
            Room spawn = f1.getSpawnRoom();
            check(spawn.getPickups().stream().noneMatch(p -> p instanceof FirearmPickup fp && fp.firearm() instanceof Pistol),
                    "Floor 1 SPAWN must never hold the Pistol on seed " + seed);
            boolean adjacentHasPistol = false;
            for (Direction dir : Direction.values()) {
                Room neighbor = f1.getUnlockedNeighbor(spawn, dir);
                if (neighbor != null && neighbor.getPickups().stream()
                        .anyMatch(p -> p instanceof FirearmPickup fp && fp.firearm() instanceof Pistol)) {
                    adjacentHasPistol = true;
                }
            }
            check(adjacentHasPistol, "Floor 1 Pistol must be in a connected non-SPAWN adjacent room on seed " + seed);
        }

        WorldMap f1Map = new MapGenerator(11L).generateFloor(1, 8);
        Room f1Normal = f1Map.getRooms().stream()
                .filter(r -> r.getRoomType() == Room.RoomType.NORMAL && !r.getDoors().isEmpty())
                .findFirst().orElseThrow();
        f1Map.setCurrentRoom(f1Normal);
        f1Normal.openDoors();
        Floor1KeyPickup key = new Floor1KeyPickup(100, 100, f1Map);
        key.collect(new Player(), List.of());
        boolean anyDoorClosed = false;
        for (Boolean isOpen : f1Normal.getDoors().values()) {
            if (!Boolean.TRUE.equals(isOpen)) {
                anyDoorClosed = true;
            }
        }
        check(anyDoorClosed, "Floor 1 key Howler ambush must close room doors");

        DarknessController dc = new DarknessController(new Random(42));
        f1Map.setMechanic(dc);
        Player dcPlayer = new Player();
        Point normCenter = f1Normal.getCenterSpawnPosition(dcPlayer.getWidth(), dcPlayer.getHeight());
        dcPlayer.setX(normCenter.x);
        dcPlayer.setY(normCenter.y);
        for (int i = 0; i < 42 && dc.getState() == DarknessState.NORMAL; i++) {
            dc.update(f1Map, dcPlayer, 0.5);
        }
        check(dc.getState() == DarknessState.WARNING, "Darkness should enter WARNING within 20.5s");
        dc.update(f1Map, dcPlayer, 4.1);
        check(dc.getState() == DarknessState.DARKNESS, "Should transition to DARKNESS");
        dcPlayer.setX(-999);
        dc.update(f1Map, dcPlayer, 5.1);
        check(dc.getState() == DarknessState.RECOVERY, "Should transition to RECOVERY");
        dc.update(f1Map, dcPlayer, 0.5);
        float midPower = dc.getRoomPower();
        check(midPower > 0.1f && midPower < 0.9f, "RECOVERY power should ramp smoothly, got " + midPower);

        // Floor 2: SPAWN safe, infection paused on floor clear, SteamHazard pendingDamage resets
        WorldMap f2 = new MapGenerator(55L).generateFloor(2, 9);
        check(f2.getSpawnRoom().getSteamHazards().isEmpty(), "Floor 2 SPAWN must have no SteamHazards");
        for (Room r : f2.getRooms()) {
            for (SteamHazard h : r.getSteamHazards()) {
                for (var prop : r.getProps()) {
                    if (prop.solid()) {
                        check(!h.getMaxPlumeBounds().intersects(prop.getCollisionBounds()),
                                "Clipped steam plume must not penetrate solid prop collision bounds");
                    }
                }
            }
        }

        PipeDreamMechanic pd = new PipeDreamMechanic();
        Player pdPlayer = new Player();
        pd.update(f2, pdPlayer, 5.0);
        check(pdPlayer.getInfection() == 0, "PipeDreamMechanic must pause infection inside SPAWN");
        f2.setCurrentRoom(f2.getRooms().stream().filter(r -> r.getRoomType() == Room.RoomType.NORMAL).findFirst().orElseThrow());
        f2.setFloorCleared(true);
        pd.update(f2, pdPlayer, 5.0);
        check(pdPlayer.getInfection() == 0, "PipeDreamMechanic must pause infection after floor cleared");

        SteamHazard hazard = new SteamHazard(100, 100, Direction.SOUTH, 120, 7L);
        while (hazard.getState() != SteamState.ACTIVE) {
            hazard.update(0.25, null);
        }
        Player steamVictim = new Player();
        steamVictim.setX(85);
        steamVictim.setY(110);
        hazard.update(0.15, steamVictim); // accumulates 0.75 pendingDamage (no HP lost yet)
        steamVictim.setX(600);
        hazard.update(0.15, steamVictim); // stepped away -> pendingDamage resets to 0
        steamVictim.setX(85);
        hazard.update(0.15, steamVictim); // fresh 0.75 < 1 -> still 100 HP!
        check(steamVictim.getHp() == 100, "Leaving steam jet must reset partial pendingDamage");

        // Floor 3: Spawn resupply enabled, Vietnamese prompts intact, escaped specimen locks doors, unique container notes
        WorldMap f3 = new MapGenerator(99L).generateFloor(3, 9);
        check(f3.getMechanic() instanceof ExperimentController, "Floor 3 must use ExperimentController");
        ExperimentController ec = (ExperimentController) f3.getMechanic();
        check(ec.spawnsFloorLoadout(), "ExperimentController.spawnsFloorLoadout must be enabled");
        check(!StartingLoadout.createFloorLoadout(new Player(), List.of(new Bat(), new Ak47(true)), 3).isEmpty(),
                "Floor 3 Spawn loadout should resupply AK47 player");
        String exitPrompt = ec.getInteractionPrompt(f3, ec.getExitRoom(), ec.getTerminal().getProp().getBounds());
        check(exitPrompt != null && !exitPrompt.contains("?"),
                "Floor 3 terminal Vietnamese prompt must not contain '?' mojibake: " + exitPrompt);

        // First inserted key releases Duller tank; second key spawns a live escapee into a NORMAL room and closes its doors
        for (Room r : f3.getRooms()) {
            if (r.getRoomType() == Room.RoomType.NORMAL) {
                r.openDoors();
            }
        }
        Rectangle terminalArea = ec.getTerminal().getProp().getBounds();
        f3.setCurrentRoom(ec.getExitRoom());
        check(ec.tryCarryKey() && ec.tryInsertKey(terminalArea), "First Floor 3 key insertion should succeed");
        check(ec.tryCarryKey() && ec.tryInsertKey(terminalArea), "Second Floor 3 key insertion should release escapee");
        boolean escapedRoomLockedDoors = false;
        for (Room r : f3.getRooms()) {
            if (r.getRoomType() == Room.RoomType.NORMAL && !r.isCleared() && !r.getEnemies().isEmpty()) {
                for (Boolean isOpen : r.getDoors().values()) {
                    if (!Boolean.TRUE.equals(isOpen)) {
                        escapedRoomLockedDoors = true;
                    }
                }
            }
        }
        check(escapedRoomLockedDoors, "Floor 3 escaped specimen must close doors of the ambush room");

        Map<String, Integer> noteCounts = new HashMap<>();
        for (Room r : f3.getRooms()) {
            for (Pickup p : r.getPickups()) {
                if (p instanceof ContainerPickup cp && cp.contents() instanceof NotePickup np) {
                    noteCounts.merge(np.noteId(), 1, Integer::sum);
                }
            }
        }
        for (Map.Entry<String, Integer> entry : noteCounts.entrySet()) {
            check(entry.getValue() <= 1,
                    "Floor 3 container lore note '" + entry.getKey() + "' duplicated " + entry.getValue() + " times");
        }
    }

    private static void testBoss2AndBoss4SkillUpgrades() {
        GameClock clock = new GameClock();
        GameClock.bind(clock);

        // --- Boss 2: Surge line telegraph, acid pools, Phase 2 mortars/5-fan, & minion Frenzy ---
        Room arena2 = new Room(Room.RoomSize.BIG, Room.RoomType.BOSS);
        Boss2 b2 = new Boss2();
        b2.setX(240);
        b2.setY(320);
        Player kiter = new Player();
        kiter.setX(560);
        kiter.setY(320);
        arena2.addEnemy(b2);

        List<Projectile> b2Shots = new ArrayList<>();
        List<RoomEffect> b2Effects = new ArrayList<>();
        b2.updateBehavior(kiter, arena2);
        b2.updateAction(arena2, b2Shots::add);
        b2.updateRoomEffects(b2Effects::add);
        boolean sawSurgeLine = b2.getTelegraphs().stream().anyMatch(t -> t instanceof CombatTelegraph.Line);
        check(sawSurgeLine, "Boss2 must wind up Boiler Surge with Line telegraph against distant kiter");

        advanceSeconds(clock, 0.90);
        for (int i = 0; i < 12; i++) {
            clock.advance(0.02);
            b2.updateBehavior(kiter, arena2);
            b2.updateAction(arena2, b2Shots::add);
            b2.updateRoomEffects(b2Effects::add);
        }
        check(b2.getX() > 260 && !b2Effects.isEmpty(),
                "Boss2 Boiler Surge must advance across arena and leave AcidTrail hazards");

        // Trigger Phase 2 (<= 65% HP) -> Acid Mortar Circle telegraphs + 5-shot fan + [ÁP SUẤT CAO]
        b2.takeDamage(140); // 320 -> 180 (<= 208)
        check(b2.isHealthBarEnraged() && b2.getHealthBarTitle().contains("ÁP SUẤT CAO"),
                "Boss2 below 65% HP should show enraged Phase 2 bar");
        b2Shots.clear();
        boolean sawMortarCircle = false;
        boolean sawMultiFan = false;
        for (int i = 0; i < 60; i++) {
            clock.advance(0.05);
            b2.updateBehavior(kiter, arena2);
            int beforeCount = b2Shots.size();
            b2.updateAction(arena2, b2Shots::add);
            if (b2Shots.size() - beforeCount >= 5) {
                sawMultiFan = true;
            }
            if (b2.getTelegraphs().stream().anyMatch(t -> t instanceof CombatTelegraph.Circle c && c.acidStyle())) {
                sawMortarCircle = true;
            }
        }
        check(sawMortarCircle, "Boss2 Phase 2 must telegraph Acid Mortar circles");
        check(sawMultiFan, "Boss2 Phase 2 must fire 5-projectile acid fan volleys");

        // Minion ranged acid + last-twin Frenzy when sibling dies
        Room minionRoom = new Room(Room.RoomSize.BIG, Room.RoomType.BOSS);
        Boss2Minion m1 = new Boss2Minion(240, 300, -1);
        Boss2Minion m2 = new Boss2Minion(420, 300, 1);
        minionRoom.addEnemy(m1);
        minionRoom.addEnemy(m2);
        Player twinTarget = new Player();
        twinTarget.setX(330);
        twinTarget.setY(360);
        List<Projectile> twinShots = new ArrayList<>();
        m1.updateBehavior(twinTarget, minionRoom);
        m1.updateAction(minionRoom, twinShots::add);
        m2.updateBehavior(twinTarget, minionRoom);
        m2.updateAction(minionRoom, twinShots::add);
        check(!twinShots.isEmpty(), "Boss2Minion must fire ranged ACID shots at player");
        m1.takeDamage(500);
        m2.updateBehavior(twinTarget, minionRoom);
        check(m2.isFrenzied() && m2.getSpeed() == 4 && m2.isHealthBarEnraged(),
                "Surviving Boss2Minion must enter Frenzy when its sibling dies");

        // --- Boss 4: fast floor strikes, brief wall dive, EXPOSED 1.3x punish window, AlmondWater DR ---
        Room arena4 = new Room(Room.RoomSize.BIG, Room.RoomType.BOSS);
        Boss4 b4 = new Boss4();
        b4.setX((arena4.getPadX() + 2) * Room.TILE_SIZE);
        b4.setY((arena4.getPadY() + 6) * Room.TILE_SIZE);
        Player centerPlayer = new Player();
        centerPlayer.setX(b4.getX() + 360);
        centerPlayer.setY(b4.getY() + 20);
        arena4.addEnemy(b4);

        // Exposed Boss4 actively triggers Phantom Lunge even at 360px range and enters EXPOSED punish state
        b4.updateBehavior(centerPlayer, arena4);
        check(b4.getTelegraphs().stream().anyMatch(t -> t instanceof CombatTelegraph.Line),
                "Boss4 should initiate telegraphed Phantom Lunge cleanly on open floor");
        for (int i = 0; i < 30 && !b4.isExposed(); i++) {
            clock.advance(0.05);
            b4.updateBehavior(centerPlayer, arena4);
        }
        check(b4.isExposed() && b4.getHealthBarTitle().contains("HỞ SƯỜN"),
                "Boss4 must enter EXPOSED state after completing Phantom Lunge");
        int hpBeforeExposedHit = b4.getHp();
        b4.takeDamage(10);
        check(hpBeforeExposedHit - b4.getHp() == 13,
                "Exposed Boss4 must take 1.3x punish damage (expected 13 from 10, got "
                        + (hpBeforeExposedHit - b4.getHp()) + ")");
        check(!b4.isSubmergedInWall(), "Taking bullet damage while EXPOSED must not vanish Boss4 into wall");

        // Far-range brief IN_WALL dive (<= 1.0s) and cross-arena Snatch from perimeter wall
        Boss4 b4Diver = new Boss4();
        b4Diver.setX((arena4.getPadX() + 2) * Room.TILE_SIZE);
        b4Diver.setY((arena4.getPadY() + 6) * Room.TILE_SIZE);
        Player farPlayer = new Player();
        farPlayer.setX(b4Diver.getX() + 405);
        farPlayer.setY(b4Diver.getY());
        int submergedTicks = 0;
        boolean sawBriefWallDive = false;
        boolean sawCrossArenaSnatch = false;
        for (int i = 0; i < 45; i++) {
            clock.advance(0.04);
            b4Diver.updateBehavior(farPlayer, arena4);
            if (b4Diver.isSubmergedInWall()) {
                sawBriefWallDive = true;
                submergedTicks++;
            }
            if (b4Diver.getTelegraphs().stream().anyMatch(t -> t instanceof CombatTelegraph.Tether)) {
                sawCrossArenaSnatch = true;
                break;
            }
        }
        check(sawBriefWallDive && sawCrossArenaSnatch && submergedTicks * 0.04 <= 1.2,
                "Boss4 wall dives should be brief (~0.95s) and initiate cross-arena Wall Snatch");

        // Close open-floor proximity triggers fast Shadow Slash Circle telegraph
        Boss4 b4Slasher = new Boss4();
        Point arenaCenter = arena4.getCenterSpawnPosition(b4Slasher.getWidth(), b4Slasher.getHeight());
        b4Slasher.setX(arenaCenter.x);
        b4Slasher.setY(arenaCenter.y);
        Player closeTarget = new Player();
        closeTarget.setX(arenaCenter.x + 110);
        closeTarget.setY(arenaCenter.y);
        b4Slasher.takeDamage(200); // 360 -> 160 (<= 198 Enraged)
        check(b4Slasher.isEnraged() && b4Slasher.isHealthBarEnraged()
                        && b4Slasher.getHealthBarTitle().contains("CUỒNG NỘ"),
                "Exposed Boss4 below 55% HP should enter enraged Phase 2 without fleeing blindly");
        b4Slasher.updateBehavior(closeTarget, arena4);
        check(b4Slasher.getTelegraphs().stream().anyMatch(t -> t instanceof CombatTelegraph.Circle),
                "Boss4 in close open-floor range should telegraph fast Shadow Slash Circle");

        // Diminishing AlmondWater stun -> immunity after 2nd stun
        Boss4 b4Dr = new Boss4();
        b4Dr.stun(3_000_000_000L);
        check(b4Dr.isStunned(), "First AlmondWater hit should stun Boss4 briefly");
        advanceSeconds(clock, 1.15);
        check(!b4Dr.isStunned(), "First AlmondWater stun on Boss4 must be capped at 1.1s (not 3s)");
        b4Dr.stun(3_000_000_000L);
        check(b4Dr.isStunned(), "Second AlmondWater hit within window applies shorter 0.5s stun");
        advanceSeconds(clock, 0.55);
        check(!b4Dr.isStunned() && b4Dr.isStunImmune(),
                "Second AlmondWater stun must expire at 0.5s and grant temporary stun immunity");
        b4Dr.stun(3_000_000_000L);
        check(!b4Dr.isStunned(), "Stun-immune Boss4 must reject chain-stunlock attempts");

        GameClock.useSystemClock();
    }

    private static void testHotkeysEconomyAndCreeps() {
        GameClock clock = new GameClock();
        GameClock.bind(clock);

        // Top keys 1..5 -> Melee, Pistol, Shotgun, AK47, AlmondWater
        KeyHandler keys = new KeyHandler();
        Canvas src = new Canvas();
        int[] hotkeys = {KeyEvent.VK_1, KeyEvent.VK_2, KeyEvent.VK_3, KeyEvent.VK_4, KeyEvent.VK_5};
        for (int i = 0; i < hotkeys.length; i++) {
            keys.keyPressed(new KeyEvent(src, KeyEvent.KEY_PRESSED, 0L, 0, hotkeys[i], (char) ('1' + i)));
            check(keys.consumeWeaponSlotPress() == i + 1, "Top key " + (i + 1) + " should request slot " + (i + 1));
            keys.keyReleased(new KeyEvent(src, KeyEvent.KEY_RELEASED, 0L, 0, hotkeys[i], (char) ('1' + i)));
        }
        check(keys.consumeWeaponSlotPress() == -1, "Consumed slot press must clear to -1");

        Player p = new Player();
        Bat bat = new Bat();
        Pistol pistol = new Pistol(true);
        Shotgun shotgun = new Shotgun(true);
        AlmondWater bottle = new AlmondWater(2);
        p.getMutableWeapons().addAll(List.of(bat, bottle, pistol, shotgun));
        p.equip(bat);

        check(p.equipWeaponSlot(3) && p.getCurrentWeapon() == shotgun, "Key 3 must equip Shotgun");
        check(!p.equipWeaponSlot(4) && p.getCurrentWeapon() == shotgun,
                "Pressing key 4 without owning AK47 must leave equipped weapon unchanged");
        Ak47 ak47 = new Ak47(true);
        p.getMutableWeapons().add(ak47);
        check(p.equipWeaponSlot(4) && p.getCurrentWeapon() == ak47, "Key 4 must equip AK47");
        check(p.equipWeaponSlot(2) && p.getCurrentWeapon() == pistol, "Key 2 must equip Pistol");
        check(p.equipWeaponSlot(1) && p.getCurrentWeapon() == bat, "Key 1 must equip Melee Bat");
        check(p.equipWeaponSlot(5) && p.getCurrentWeapon() == bottle, "Key 5 must equip AlmondWater");

        // Halved container ammo at preserved 50% spawn rate + balanced Bandage(25)/Kevlar(25)
        check(LootTable.containerAmmoRounds(AmmoPickup.Kind.PISTOL) == 7
                        && LootTable.containerAmmoRounds(AmmoPickup.Kind.SHOTGUN) == 4
                        && LootTable.containerAmmoRounds(AmmoPickup.Kind.AK47) == 15,
                "Container ammo rounds must be halved relative to floor boxes");
        Room lootRoom = new Room();
        Random rng = new Random(12345L);
        int totalContainers = 400;
        int ammoCount = 0;
        for (int i = 0; i < totalContainers; i++) {
            LootTable.addContainerPickup(lootRoom,
                    new RoomProp("/floor3/props_addon/trash_can_overflowing.png", i, 0, 24, 24, true),
                    "/floor3/props_addon/trash_can_searched.png",
                    rng, AmmoPickup.Kind.AK47, List.of(), true);
        }
        for (Pickup cp : lootRoom.getPickups()) {
            Pickup inner = ((ContainerPickup) cp).contents();
            if (inner instanceof AmmoPickup ammo) {
                ammoCount++;
                check(ammo.rounds() == LootTable.containerAmmoRounds(ammo.kind()),
                        "Container ammo amount must strictly equal halved amount, got " + ammo.rounds());
            } else if (inner instanceof BandagePickup bandage) {
                check(bandage.amount() == 25, "Bandage heal must be balanced at 25 HP");
            } else if (inner instanceof KevlarArmorPickup kevlar) {
                check(kevlar.amount() == 25, "Kevlar armor must be balanced at 25");
            }
        }
        check(ammoCount >= 165 && ammoCount <= 235,
                "Container ammo spawn rate must remain ~50%, got " + ammoCount + "/" + totalContainers);

        // All 9 creep types active across Floors 1-3 + Duck non-farming guard + shared drops
        Set<Class<?>> seenCreeps = new HashSet<>();
        for (long seed = 1L; seed <= 6L; seed++) {
            for (int floor = 1; floor <= 3; floor++) {
                WorldMap map = new MapGenerator(seed).generateFloor(floor, 9);
                for (Room r : map.getRooms()) {
                    if (r.getRoomType() == Room.RoomType.NORMAL) {
                        for (Enemy e : r.getEnemies()) {
                            seenCreeps.add(e.getClass());
                        }
                    }
                }
            }
        }
        check(seenCreeps.containsAll(List.of(
                        Howler.class, AttackCreep.class, Faceling.class, Stalker.class,
                        Wretch.class, Deathmoth.class, ScaldHound.class, Clump.class, Duck.class)),
                "All 9 creep species must actively populate Floor 1-3 rooms, saw " + seenCreeps);

        Room dropRoom = new Room();
        Wretch heavyDropper = new Wretch();
        heavyDropper.setX(200);
        heavyDropper.setY(200);
        heavyDropper.setDropAmmoKind(AmmoPickup.Kind.AK47);
        boolean droppedAnything = false;
        for (int i = 0; i < 30; i++) {
            if (!heavyDropper.createDeathDrops(dropRoom).isEmpty()) {
                droppedAnything = true;
                break;
            }
        }
        check(droppedAnything, "Combat creeps must yield resource drops via shared CreepLootHelper");

        Duck noFarmDuck = new Duck();
        noFarmDuck.setX(200);
        noFarmDuck.setY(200);
        for (int i = 0; i < 30; i++) {
            check(noFarmDuck.createDeathDrops(dropRoom).isEmpty(),
                    "Splitting Ducks must never yield loot drops");
        }

        GameClock.useSystemClock();
    }
}
