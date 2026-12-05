package test;

import audio.AudioConfig;
import audio.AudioManager;
import audio.SoundEngine;
import audio.SoundId;
import audio.SoundService;
import game.GameClock;
import java.util.ArrayList;
import java.util.List;
import map.Room;
import model.Projectile;
import model.boss.Boss1;
import model.boss.Boss4;
import model.boss.boss2.Boss2;
import model.creep.AttackCreep;
import model.creep.Duck;
import model.creep.Stalker;
import model.creep.Wretch;
import model.pickup.AmmoPickup;
import model.pickup.BandagePickup;
import model.pickup.ContainerPickup;
import model.pickup.FirearmPickup;
import model.pickup.KevlarArmorPickup;
import model.pickup.LiquidPain;
import model.pickup.NotePickup;
import model.player.Player;
import model.prop.RoomProp;
import model.weapon.AlmondWater;
import model.weapon.Weapon;
import model.weapon.firearm.Ak47;
import model.weapon.firearm.Pistol;
import model.weapon.firearm.Shotgun;
import model.weapon.melee.Bat;

/**
 * Automated verification suite for the audio subsystem:
 * config completeness, WAV decoding (including 24-bit transcoding),
 * volume/mute math, and deterministic gameplay trigger checks via spy engine.
 */
public final class AudioTest {

    private static final class SpySoundEngine implements SoundEngine {
        final List<SoundId> played = new ArrayList<>();
        final List<SoundId> startedLoops = new ArrayList<>();
        final List<SoundId> stoppedLoops = new ArrayList<>();
        SoundId ambient;
        SoundId overlayAmbient;
        float master = 0.85f;
        float ambientVol = 0.65f;
        float sfxVol = 0.85f;
        boolean muted;

        void clear() {
            played.clear();
            startedLoops.clear();
            stoppedLoops.clear();
        }

        @Override public void play(SoundId id) { played.add(id); }
        @Override public void play(SoundId id, float gainScale) { played.add(id); }
        @Override public void playLoop(SoundId id) { startedLoops.add(id); }
        @Override public void stopLoop(SoundId id) { stoppedLoops.add(id); }
        @Override public void stopAllSfxLoops() { stoppedLoops.clear(); }
        @Override public void setAmbient(SoundId id) { ambient = id; }
        @Override public void setOverlayAmbient(SoundId id) { overlayAmbient = id; }
        @Override public float getMasterVolume() { return master; }
        @Override public void setMasterVolume(float v) { master = AudioConfig.clamp01(v); }
        @Override public float getAmbientVolume() { return ambientVol; }
        @Override public void setAmbientVolume(float v) { ambientVol = AudioConfig.clamp01(v); }
        @Override public float getSfxVolume() { return sfxVol; }
        @Override public void setSfxVolume(float v) { sfxVol = AudioConfig.clamp01(v); }
        @Override public boolean isMuted() { return muted; }
        @Override public void setMuted(boolean m) { muted = m; }
        @Override public void close() {}
    }

    public static void main(String[] args) {
        testConfigCompletenessAndWavDecoding();
        testGainAndDecibelMath();
        testPlayerAndWeaponSoundTriggers();
        testPickupSoundTriggers();
        testEnemyAndBossSoundTriggers();
        System.out.println("AudioTest PASSED (" + SoundId.values().length + " SoundIds verified)");
    }

    private static void testConfigCompletenessAndWavDecoding() {
        AudioConfig cfg = AudioConfig.loadDefault();
        for (SoundId id : SoundId.values()) {
            AudioConfig.SoundEntry entry = cfg.getEntry(id);
            assert entry != null : "Missing audio.properties entry for " + id;
            AudioManager.DecodedAudio decoded = AudioManager.decodeWavResource(entry.resourcePath());
            assert decoded != null : "Failed to decode WAV for " + id + " at " + entry.resourcePath();
            assert decoded.pcmData().length > 0 : "Empty PCM data for " + id;
            assert decoded.format().getSampleSizeInBits() == 16
                    : "Expected 16-bit transcoded PCM for " + id + ", got " + decoded.format().getSampleSizeInBits();
        }
    }

    private static void testGainAndDecibelMath() {
        AudioConfig cfg = AudioConfig.loadDefault();
        AudioManager manager = new AudioManager(cfg);
        AudioConfig.SoundEntry amb = cfg.getEntry(SoundId.AMBIENT_FLOOR_1);
        AudioConfig.SoundEntry sfx = cfg.getEntry(SoundId.WEAPON_AK47_SHOT);

        manager.setMasterVolume(0.5f);
        manager.setAmbientVolume(0.5f);
        manager.setSfxVolume(0.8f);
        float expectedAmb = amb.baseGain() * 0.5f * 0.5f;
        float expectedSfx = sfx.baseGain() * 0.8f * 0.5f;
        assert Math.abs(manager.computeEffectiveGain(amb, 1.0f) - expectedAmb) < 1e-4f : "Ambient gain mismatch";
        assert Math.abs(manager.computeEffectiveGain(sfx, 1.0f) - expectedSfx) < 1e-4f : "SFX gain mismatch";

        manager.setMuted(true);
        assert manager.computeEffectiveGain(amb, 1.0f) == 0f : "Muted ambient must be 0";
        assert manager.computeEffectiveGain(sfx, 1.0f) == 0f : "Muted SFX must be 0";

        assert AudioManager.linearToDecibels(0f, -80f, 6f) == -80f : "0 gain must map to minDb";
        assert Math.abs(AudioManager.linearToDecibels(1f, -80f, 6f)) < 1e-4f : "1.0 gain must map to 0 dB";
        assert AudioManager.linearToDecibels(0.5f, -80f, 6f) < -5.5f : "0.5 gain must be ~-6 dB";
        manager.close();
    }

    private static void advanceSeconds(GameClock clock, double seconds) {
        int steps = Math.max(1, (int) Math.ceil(seconds / GameClock.MAX_STEP_SECONDS));
        double dt = seconds / steps;
        for (int i = 0; i < steps; i++) {
            clock.advance(dt);
        }
    }

    private static void testPlayerAndWeaponSoundTriggers() {
        SpySoundEngine spy = new SpySoundEngine();
        SoundService.setEngine(spy);
        GameClock clock = new GameClock();
        GameClock.bind(clock);
        try {
            Room room = new Room();
            Player player = new Player();
            player.setX(200);
            player.setY(200);

            assert player.startDash(1, 0);
            assert spy.played.contains(SoundId.PLAYER_DASH) : "Expected PLAYER_DASH";

            advanceSeconds(clock, (Player.DASH_DURATION_MS + 50) / 1000.0);
            spy.clear();
            player.takeDamage(10); // absorbed by 30 default armor after dash i-frames end
            assert spy.played.contains(SoundId.PLAYER_ARMOR_HIT) : "Expected PLAYER_ARMOR_HIT";

            advanceSeconds(clock, 0.55);
            spy.clear();
            player.takeDamage(50); // breaks armor and deals HP damage after hit i-frames expire
            assert spy.played.contains(SoundId.PLAYER_HURT) : "Expected PLAYER_HURT";

            spy.clear();
            player.applyStun(300);
            assert spy.played.contains(SoundId.PLAYER_STUN) : "Expected PLAYER_STUN";

            spy.clear();
            List<Projectile> spawned = new ArrayList<>();
            Ak47 ak = new Ak47(true);
            assert ak.tryAttack(player, room, spawned::add);
            assert spy.played.contains(SoundId.WEAPON_AK47_SHOT) : "Expected WEAPON_AK47_SHOT";

            spy.clear();
            Pistol emptyPistol = new Pistol(false);
            assert !emptyPistol.tryAttack(player, room, spawned::add);
            assert spy.played.contains(SoundId.WEAPON_DRY_FIRE) : "Expected WEAPON_DRY_FIRE";

            spy.clear();
            Pistol loadedPistol = new Pistol(true);
            assert loadedPistol.tryAttack(player, room, spawned::add);
            assert spy.played.contains(SoundId.WEAPON_PISTOL_SHOT) : "Expected WEAPON_PISTOL_SHOT";
            loadedPistol.addAmmo(5);
            spy.clear();
            assert loadedPistol.startReload();
            assert spy.played.contains(SoundId.WEAPON_RELOAD) : "Expected WEAPON_RELOAD";

            spy.clear();
            Shotgun shotgun = new Shotgun(true);
            assert shotgun.tryAttack(player, room, spawned::add);
            assert spy.played.contains(SoundId.WEAPON_SHOTGUN_SHOT) : "Expected WEAPON_SHOTGUN_SHOT";

            spy.clear();
            AttackCreep creep = new AttackCreep();
            creep.setX(player.getX() + 30);
            creep.setY(player.getY());
            room.addEnemy(creep);
            Bat bat = new Bat();
            assert bat.tryAttack(player, room, spawned::add);
            assert spy.played.contains(SoundId.WEAPON_BAT_SWING) : "Expected WEAPON_BAT_SWING";
            assert spy.played.contains(SoundId.WEAPON_BAT_HIT) : "Expected WEAPON_BAT_HIT";

            spy.clear();
            Projectile bullet = new Projectile(creep.getCenterX(), creep.getCenterY(), 1, 0, 10, 5);
            bullet.hitCombatant(creep);
            assert spy.played.contains(SoundId.COMBAT_FLESH_HIT) : "Expected COMBAT_FLESH_HIT";

            spy.clear();
            Projectile wallBullet = new Projectile(1, 1, -1, 0, 10, 5);
            wallBullet.update(room);
            assert spy.played.contains(SoundId.COMBAT_BULLET_WALL) : "Expected COMBAT_BULLET_WALL";

            spy.clear();
            AlmondWater water = new AlmondWater(1);
            assert water.use(player, List.of());
            assert spy.played.contains(SoundId.WEAPON_ALMOND_WATER) : "Expected WEAPON_ALMOND_WATER";

            spy.clear();
            player.takeDirectDamage(500);
            assert player.isDead();
            assert spy.played.contains(SoundId.PLAYER_DEATH) : "Expected PLAYER_DEATH";
        } finally {
            GameClock.useSystemClock();
            SoundService.reset();
        }
    }

    private static void testPickupSoundTriggers() {
        SpySoundEngine spy = new SpySoundEngine();
        SoundService.setEngine(spy);
        try {
            Player player = new Player();
            player.takeDirectDamage(30);
            List<Weapon> weapons = new ArrayList<>();
            weapons.add(new Ak47(false));

            spy.clear();
            new AmmoPickup(0, 0, AmmoPickup.Kind.AK47).collect(player, weapons);
            assert spy.played.contains(SoundId.INTERACT_PICKUP) : "Expected INTERACT_PICKUP";

            spy.clear();
            new BandagePickup(0, 0).collect(player, weapons);
            assert spy.played.contains(SoundId.INTERACT_BANDAGE_HEAL) : "Expected INTERACT_BANDAGE_HEAL";

            spy.clear();
            new KevlarArmorPickup(0, 0).collect(player, weapons);
            assert spy.played.contains(SoundId.INTERACT_ARMOR_EQUIP) : "Expected INTERACT_ARMOR_EQUIP";

            spy.clear();
            ContainerPickup container = new ContainerPickup(
                    new RoomProp("/pickups/pickup_kevlar_armor.png", 0, 0, 32, 32, false),
                    "/pickups/pickup_kevlar_armor.png",
                    new KevlarArmorPickup(0, 0)
            );
            container.collect(player, weapons);
            assert spy.played.contains(SoundId.INTERACT_CONTAINER_OPEN) : "Expected INTERACT_CONTAINER_OPEN";

            spy.clear();
            new NotePickup(0, 0, "boss1", "Read").collect(player, weapons);
            assert spy.played.contains(SoundId.INTERACT_NOTE_OPEN) : "Expected INTERACT_NOTE_OPEN";

            spy.clear();
            new FirearmPickup(new RoomProp("/pickups/ammor.png", 0, 0, 32, 32, false), new Pistol(true))
                    .collect(player, weapons);
            assert spy.played.contains(SoundId.WEAPON_SWAP) : "Expected WEAPON_SWAP";

            spy.clear();
            new LiquidPain(0, 0).collect(player, weapons);
            assert spy.played.contains(SoundId.INTERACT_LIQUID_PAIN) : "Expected INTERACT_LIQUID_PAIN";
        } finally {
            GameClock.useSystemClock();
            SoundService.reset();
        }
    }

    private static void testEnemyAndBossSoundTriggers() {
        SpySoundEngine spy = new SpySoundEngine();
        SoundService.setEngine(spy);
        try {
            Boss1 boss1 = new Boss1();
            boss1.onRoomEntered();
            assert spy.played.contains(SoundId.BOSS1_ROAR) : "Expected BOSS1_ROAR";
            boss1.takeDamage(500);
            assert spy.played.contains(SoundId.BOSS_DEATH_ROAR) : "Expected BOSS_DEATH_ROAR";

            spy.clear();
            Boss2 boss2 = new Boss2();
            boss2.onRoomEntered();
            assert spy.played.contains(SoundId.BOSS2_ROAR) : "Expected BOSS2_ROAR";
            boss2.takeDamage(200); // drops below 30% -> split
            assert spy.played.contains(SoundId.ENEMY_SPLIT) : "Expected ENEMY_SPLIT";

            spy.clear();
            Boss4 boss4 = new Boss4();
            boss4.onRoomEntered();
            assert spy.played.contains(SoundId.BOSS4_ROAR) : "Expected BOSS4_ROAR";
            boss4.takeDamage(500);
            assert spy.played.contains(SoundId.BOSS_DEATH_ROAR) : "Expected BOSS_DEATH_ROAR for Boss4";

            spy.clear();
            Wretch wretch = new Wretch();
            wretch.takeDamage(80); // triggers enrage <= 50% HP
            assert spy.played.contains(SoundId.ENEMY_WRETCH_ENRAGE) : "Expected ENEMY_WRETCH_ENRAGE";

            spy.clear();
            Stalker stalker = new Stalker();
            stalker.takeDamage(10); // becomes aggressive
            assert spy.played.contains(SoundId.ENEMY_CREEP_AGGRO) : "Expected ENEMY_CREEP_AGGRO";

            spy.clear();
            Duck duck = new Duck();
            duck.takeDamage(50);
            assert spy.played.contains(SoundId.ENEMY_DUCK_QUACK) : "Expected ENEMY_DUCK_QUACK";
        } finally {
            GameClock.useSystemClock();
            SoundService.reset();
        }
    }
}
