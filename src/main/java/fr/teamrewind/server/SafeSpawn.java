package fr.teamrewind.server;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Poser quelqu'un en lieu sur : sol plein, ni eau ni lave ni feu, et de la place pour la tete. Sert au depart de la
 * partie (les joueurs attendent en spectateurs, dans les airs ou dans la roche : sans ca, ils tomberaient de haut ou
 * naitraient dans un bloc) et a l'attente (ils restent pres du point de depart).
 */
final class SafeSpawn {
    private SafeSpawn() {}

    /** Hauteur en dessous / au-dessus du point de depart que les joueurs peuvent atteindre pendant l'attente. */
    private static final double BELOW = 4.0;
    private static final double ABOVE = 16.0;

    private static boolean harmfulFloor(BlockState s) {
        return s.is(Blocks.MAGMA_BLOCK) || s.is(Blocks.CACTUS) || s.is(Blocks.CAMPFIRE) || s.is(Blocks.SOUL_CAMPFIRE)
                || s.is(Blocks.FIRE) || s.is(Blocks.SOUL_FIRE) || s.is(Blocks.SWEET_BERRY_BUSH)
                || s.is(Blocks.WITHER_ROSE) || s.is(Blocks.POWDER_SNOW) || s.is(Blocks.LAVA);
    }

    private static boolean harmfulAir(BlockState s) {
        return !s.getFluidState().isEmpty() || s.is(Blocks.FIRE) || s.is(Blocks.SOUL_FIRE) || s.is(Blocks.CACTUS)
                || s.is(Blocks.SWEET_BERRY_BUSH) || s.is(Blocks.WITHER_ROSE) || s.is(Blocks.POWDER_SNOW);
    }

    /** Vrai si {@code feet} (la case des pieds) est une position sure : sol plein dessous, trois cases libres au-dessus. */
    static boolean isSafe(ServerLevel level, BlockPos feet) {
        BlockPos below = feet.below();
        BlockState floor = level.getBlockState(below);
        if (!floor.isFaceSturdy(level, below, Direction.UP) || !floor.getFluidState().isEmpty() || harmfulFloor(floor)) {
            return false;
        }
        for (int dy = 0; dy < 3; dy++) {
            BlockPos pos = feet.above(dy);
            BlockState state = level.getBlockState(pos);
            if (!state.getCollisionShape(level, pos).isEmpty() || harmfulAir(state)) return false;
        }
        return true;
    }

    /** La case des pieds juste au-dessus du sol de cette colonne (charge le morceau de carte si besoin), ou null. */
    @Nullable
    private static BlockPos surface(ServerLevel level, int x, int z) {
        level.getChunk(x >> 4, z >> 4);
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        if (y <= level.getMinBuildHeight() + 1) return null;
        return new BlockPos(x, y, z);
    }

    /** Cherche, en cercles de plus en plus larges, un point sur a moins de {@code maxRadius} blocs de {@code around}. */
    @Nullable
    static BlockPos find(ServerLevel level, BlockPos around, int maxRadius) {
        for (int r = 0; r <= maxRadius; r += 2) {
            int steps = r == 0 ? 1 : Math.max(8, r * 4);
            for (int i = 0; i < steps; i++) {
                double angle = Math.PI * 2.0 * i / steps;
                int x = around.getX() + (int) Math.round(Math.cos(angle) * r);
                int z = around.getZ() + (int) Math.round(Math.sin(angle) * r);
                BlockPos feet = surface(level, x, z);
                if (feet != null && isSafe(level, feet)) return feet;
            }
        }
        return null;
    }

    /**
     * Un point sur sur l'anneau de rayon {@code radius} autour de {@code center} (place numero {@code index} sur
     * {@code count}), pour ne pas empiler tout le monde au meme endroit. A defaut, le centre.
     */
    static BlockPos ringSpot(ServerLevel level, BlockPos center, int index, int count, double radius) {
        if (count <= 1) return center;
        double angle = Math.PI * 2.0 * index / count;
        BlockPos target = center.offset((int) Math.round(Math.cos(angle) * radius), 0, (int) Math.round(Math.sin(angle) * radius));
        BlockPos found = find(level, target, 6);
        return found != null ? found : center;
    }

    /** Pose le joueur sur ce point, sans elan ni chute en cours. */
    static void place(ServerPlayer p, ServerLevel level, BlockPos feet) {
        p.teleportTo(level, feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5, p.getYRot(), p.getXRot());
        p.setDeltaMovement(Vec3.ZERO);
        p.fallDistance = 0.0F;
        p.hurtMarked = true;
    }

    /**
     * Ramene le joueur dans le cylindre de {@code radius} blocs autour de {@code center} (et dans une bande de hauteur
     * raisonnable). Renvoie vrai s'il a fallu le deplacer.
     */
    static boolean confine(ServerPlayer p, ServerLevel level, BlockPos center, double radius) {
        if (!p.level().dimension().equals(level.dimension())) {
            place(p, level, center);
            return true;
        }
        double cx = center.getX() + 0.5;
        double cz = center.getZ() + 0.5;
        double dx = p.getX() - cx;
        double dz = p.getZ() - cz;
        double dist = Math.sqrt(dx * dx + dz * dz);
        double minY = center.getY() - BELOW;
        double maxY = center.getY() + ABOVE;
        if (dist <= radius && p.getY() >= minY && p.getY() <= maxY) return false;

        double k = dist > radius ? (radius - 1.0) / dist : 1.0;
        double ny = Math.max(minY, Math.min(maxY, p.getY()));
        p.connection.teleport(cx + dx * k, ny, cz + dz * k, p.getYRot(), p.getXRot());
        return true;
    }
}
