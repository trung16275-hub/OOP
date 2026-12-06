package screens.gameplay;

import audio.SoundId;
import audio.SoundService;
import map.Room;
import map.WorldMap;
import model.combatant.enemy.Enemy;
import model.combatant.Projectile;
import model.combatant.enemy.boss.Boss4;
import model.note.EnemyNote;
import model.pickup.NotePickup;
import model.combatant.player.Player;
import model.weapon.Weapon;
import model.weapon.AlmondWater;
import model.weapon.firearm.Firearm;
import model.weapon.firearm.Pistol;
import model.weapon.melee.Bat;
import screens.input.KeyHandler;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

final class PlayerController {
    private final KeyHandler input;
    private Player player;
    private List<Weapon> weapons;
    private EnemyNote openNote;

    PlayerController(KeyHandler input) {
        this.input = input;
    }

    void reset() {
        player = new Player();
        weapons = new ArrayList<>();
        openNote = null;
    }

    Player getPlayer() {
        return player;
    }

    List<Weapon> getWeapons() {
        return weapons;
    }

    Weapon[] getWeaponSlots() {
        return new Weapon[] {weaponForSlot(1), weaponForSlot(2), weaponForSlot(3)};
    }

    int getAlmondWaterCount() {
        int count = 0;
        for (Weapon weapon : weapons) {
            if (weapon instanceof AlmondWater water) {
                count += water.getUsesLeft();
            }
        }
        return count;
    }

    void updateWeapons() {
        int slot = input.consumeWeaponSlotPress();
        if (slot != 0) {
            equipWeaponSlot(slot);
        }
        if (player.getCurrentWeapon() instanceof Firearm activeFirearm) {
            activeFirearm.updateReload();
        }
        if (input.consumeReloadPress() && !player.isDashing() && !player.isMovementLocked()
                && player.getCurrentWeapon() instanceof Firearm activeFirearm && activeFirearm.startReload()) {
            player.stopAttackAnimation();
        }
    }

    private Weapon weaponForSlot(int slot) {
        for (int i = weapons.size() - 1; i >= 0; i--) {
            Weapon weapon = weapons.get(i);
            boolean matches = switch (slot) {
                case 1 -> weapon instanceof Firearm && !(weapon instanceof Pistol);
                case 2 -> weapon instanceof Pistol;
                case 3 -> weapon instanceof Bat;
                default -> false;
            };
            if (matches) return weapon;
        }
        return null;
    }

    private void equipWeaponSlot(int slot) {
        Weapon target = weaponForSlot(slot);
        if (target == null || target == player.getCurrentWeapon()) {
            return;
        }
        cancelReload();
        player.equip(target);
        player.stopAttackAnimation();
        SoundService.play(SoundId.WEAPON_SWAP);
    }

    void prepareForFloorChange() {
        cancelReload();
        player.stopAttackAnimation();
    }

    private void cancelReload() {
        if (player.getCurrentWeapon() instanceof Firearm firearm) {
            firearm.cancelReload();
        }
    }

    void move(Room room) {
        double moveX = 0;
        double moveY = 0;
        if (input.upPressed) moveY--;
        if (input.downPressed) moveY++;
        if (input.leftPressed) moveX--;
        if (input.rightPressed) moveX++;
        if (moveX != 0 && moveY != 0) {
            moveX *= 0.7071;
            moveY *= 0.7071;
        }

        int strugglePresses = input.consumeStrugglePresses();
        if (player.isGrabbed() && strugglePresses > 0) {
            input.consumePickupPress();
            struggle(room, strugglePresses);
        }

        int dashPresses = input.consumeDashPresses();
        if (dashPresses > 0 && !player.isGrabbed()) {
            player.startDash(moveX, moveY);
        }

        if (!player.isMovementLocked()) {
            if (player.isDashing()) {
                player.setAimDirection(player.getDashDirectionX(), player.getDashDirectionY());
                player.setFlashlightDirection(player.getDashDirectionX(), player.getDashDirectionY());
            } else if (moveX != 0 || moveY != 0) {
                player.setAimDirection(moveX, moveY);
                player.setFlashlightDirection(moveX, moveY);
            }
        }
        player.updateMovement(moveX, moveY, room);
    }

    private void struggle(Room room, int presses) {
        for (Enemy enemy : room.getEnemies()) {
            if (enemy instanceof Boss4 duller && duller.isGrabbingPlayer()) {
                for (int i = 0; i < presses && player.isGrabbed(); i++) {
                    duller.onPlayerStruggle(player);
                }
                return;
            }
        }
    }

    void updateMovementState(double previousX, double previousY) {
        double movedX = player.getX() - previousX;
        double movedY = player.getY() - previousY;
        player.setMoving(movedX != 0 || movedY != 0);
        if (player.isMoving() && !player.isDashing() && !player.isDead() && !player.isMovementLocked()) {
            SoundService.playLoop(SoundId.PLAYER_FOOTSTEP_LOOP);
        } else {
            SoundService.stopLoop(SoundId.PLAYER_FOOTSTEP_LOOP);
        }
    }

    // Returns true when reading a note or a fatal pickup ends the current tick.
    boolean interact(WorldMap worldMap, Room room) {
        if (player.isGrabbed()) {
            input.consumePickupPress();
            return false;
        }
        if (!input.consumePickupPress() || worldMap.getMechanic().tryInteract(worldMap, player)) {
            return false;
        }
        String noteId = room.findNearbyEnemyNote(player.getMovementBounds());
        if (noteId != null) {
            openNote = EnemyNote.find(noteId);
            if (openNote != null) {
                SoundService.play(SoundId.INTERACT_NOTE_OPEN);
                SoundService.stopLoop(SoundId.PLAYER_FOOTSTEP_LOOP);
                return true;
            }
        }
        if (room.collectNearestPickup(player, weapons) instanceof NotePickup note) {
            openNote = EnemyNote.find(note.noteId());
            if (openNote != null) {
                SoundService.stopLoop(SoundId.PLAYER_FOOTSTEP_LOOP);
                return true;
            }
        }
        return player.isDead();
    }

    EnemyNote getOpenNote() {
        return openNote;
    }

    void clearNote() {
        openNote = null;
    }

    void interruptNote() {
        input.consumePickupPress();
        clearNote();
    }

    boolean updateOpenNote(boolean closeNote) {
        if (openNote == null) return false;

        SoundService.stopLoop(SoundId.PLAYER_FOOTSTEP_LOOP);
        boolean toggleNote = input.consumePickupPress();
        input.consumeDashPresses();
        input.consumeStrugglePresses();
        input.consumeWeaponSlotPress();
        input.consumeAlmondWaterPress();
        input.consumeReloadPress();
        if (closeNote || toggleNote) {
            clearNote();
            player.startInteractAnimation();
            SoundService.play(SoundId.INTERACT_NOTE_OPEN);
        }
        return true;
    }

    void updateAttack(Room room, Consumer<Projectile> spawnProjectile) {
        boolean threwWater = input.consumeAlmondWaterPress() && throwAlmondWater(room, spawnProjectile);
        if (player.isDashing() || player.isMovementLocked()) {
            player.stopAttackAnimation();
        } else if (!threwWater && input.spacePressed) {
            player.requestWeaponAttack();
        }
        player.updateAction(room, spawnProjectile);
    }

    private boolean throwAlmondWater(Room room, Consumer<Projectile> spawnProjectile) {
        for (Weapon weapon : weapons) {
            if (weapon instanceof AlmondWater water && water.getUsesLeft() > 0) {
                return player.throwAlmondWater(water, room, spawnProjectile);
            }
        }
        return false;
    }
}
