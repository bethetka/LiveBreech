package net.bethetka.livebreech.entity;

import net.bethetka.livebreech.cannon.SableCannonAttachment;
import net.bethetka.livebreech.cannon.SableCannonMount;
import net.bethetka.livebreech.cannon.SableCannonRegistry;
import net.bethetka.livebreech.cannon.firing.SableAutocannonFiring;
import net.bethetka.livebreech.registry.LBModEntities;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import rbasamoyai.createbigcannons.cannon_control.fixed_cannon_mount.FixedCannonMountBlockEntity;
import rbasamoyai.createbigcannons.cannons.autocannon.breech.AutocannonBreechBlock;

/**
 * Lightweight invisible mountable seat attached to an assembled Handle Autocannon Sable SubLevel.
 * Enables manual mouse aiming, 2x zoom, left-click firing, and scroll fire-rate control.
 */
public class SableAutocannonSeatEntity extends Entity {

    private static final EntityDataAccessor<Optional<UUID>> DATA_SUBLEVEL_ID =
            SynchedEntityData.defineId(SableAutocannonSeatEntity.class, EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<BlockPos> DATA_BREECH_POS =
            SynchedEntityData.defineId(SableAutocannonSeatEntity.class, EntityDataSerializers.BLOCK_POS);
    private static final EntityDataAccessor<Integer> DATA_ORIENTATION =
            SynchedEntityData.defineId(SableAutocannonSeatEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_MAX_ELEVATION =
            SynchedEntityData.defineId(SableAutocannonSeatEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_MAX_DEPRESSION =
            SynchedEntityData.defineId(SableAutocannonSeatEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_ROTATION_COEFF =
            SynchedEntityData.defineId(SableAutocannonSeatEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> DATA_FIXED_MOUNT =
            SynchedEntityData.defineId(SableAutocannonSeatEntity.class, EntityDataSerializers.BOOLEAN);

    public SableAutocannonSeatEntity(EntityType<? extends SableAutocannonSeatEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    public static SableAutocannonSeatEntity create(
            ServerLevel level,
            SableCannonMount mount,
            SableCannonAttachment att,
            ServerSubLevel subLevel
    ) {
        SableAutocannonSeatEntity seat = new SableAutocannonSeatEntity(LBModEntities.SABLE_AUTOCANNON_SEAT.get(), level);
        seat.configure(mount, att);
        Vec3 worldSeat = computeSeatWorldPos(subLevel, att.getPlotBreechPos(), att.getInitialOrientation());
        seat.setPos(worldSeat.x, worldSeat.y, worldSeat.z);
        return seat;
    }

    public void configure(SableCannonMount mount, SableCannonAttachment att) {
        this.entityData.set(DATA_SUBLEVEL_ID, Optional.of(att.getSubLevelId()));
        this.entityData.set(DATA_BREECH_POS, att.getPlotBreechPos());
        this.entityData.set(DATA_ORIENTATION, att.getInitialOrientation().ordinal());
        this.entityData.set(DATA_MAX_ELEVATION, mount.lb$getMaxElevation());
        this.entityData.set(DATA_MAX_DEPRESSION, mount.lb$getMaxDepression());
        this.entityData.set(DATA_ROTATION_COEFF, att.getRotationCoefficient());
        this.entityData.set(DATA_FIXED_MOUNT, mount.lb$asBlockEntity() instanceof FixedCannonMountBlockEntity);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_SUBLEVEL_ID, Optional.empty());
        builder.define(DATA_BREECH_POS, BlockPos.ZERO);
        builder.define(DATA_ORIENTATION, Direction.NORTH.ordinal());
        builder.define(DATA_MAX_ELEVATION, 90.0f);
        builder.define(DATA_MAX_DEPRESSION, 90.0f);
        builder.define(DATA_ROTATION_COEFF, 0.5f);
        builder.define(DATA_FIXED_MOUNT, false);
    }

    @Nullable
    public UUID getCannonSubLevelId() {
        return this.entityData.get(DATA_SUBLEVEL_ID).orElse(null);
    }

    public BlockPos getPlotBreechPos() {
        return this.entityData.get(DATA_BREECH_POS);
    }

    public Direction getInitialOrientation() {
        int ord = this.entityData.get(DATA_ORIENTATION);
        Direction[] vals = Direction.values();
        return ord >= 0 && ord < vals.length ? vals[ord] : Direction.NORTH;
    }

    public float getMaxElevation() {
        return this.entityData.get(DATA_MAX_ELEVATION);
    }

    public float getMaxDepression() {
        return this.entityData.get(DATA_MAX_DEPRESSION);
    }

    public float getRotationCoefficient() {
        return this.entityData.get(DATA_ROTATION_COEFF);
    }

    public boolean isFixedMount() {
        return this.entityData.get(DATA_FIXED_MOUNT);
    }

    @Nullable
    public SubLevel resolveSubLevel() {
        UUID id = this.getCannonSubLevelId();
        if (id == null) {
            return null;
        }
        SubLevelContainer container = SubLevelContainer.getContainer(this.level());
        if (container == null) {
            return null;
        }
        SubLevel sub = container.getSubLevel(id);
        return sub != null && !sub.isRemoved() ? sub : null;
    }

    public static Vec3 computeSeatWorldPos(SubLevel subLevel, BlockPos plotBreechPos, Direction initialOrientation) {
        Vec3 normal = new Vec3(initialOrientation.step());
        // Matches PitchOrientedContraptionEntity.getPassengerPosition:
        // seatPos = breech.relative(dir.getOpposite()), offset by -0.25 * dir -> total -1.25 * dir from breech center
        Vec3 localPos = Vec3.atCenterOf(plotBreechPos).add(normal.scale(-1.25)).add(0.0, -0.35, 0.0);
        return subLevel.logicalPose().transformPosition(localPos);
    }

    @Override
    public void tick() {
        super.tick();

        SubLevel subLevel = this.resolveSubLevel();
        if (!this.level().isClientSide) {
            if (this.getPassengers().isEmpty() || subLevel == null || !(this.level() instanceof ServerLevel serverLevel)) {
                this.discard();
                return;
            }
            SableCannonMount mount = SableCannonRegistry.findBySubLevel(serverLevel, subLevel.getUniqueId());
            if (mount == null || mount.lb$getSableCannon() == null) {
                this.ejectPassengers();
                this.discard();
                return;
            }
            BlockState breechState = serverLevel.getBlockState(this.getPlotBreechPos());
            if (!(breechState.getBlock() instanceof AutocannonBreechBlock)
                    || !breechState.getValue(AutocannonBreechBlock.HANDLE)) {
                this.ejectPassengers();
                this.discard();
                return;
            }
            // Refresh limits/coeff if needed
            this.configure(mount, mount.lb$getSableCannon());
        }

        if (subLevel != null) {
            Vec3 seatPos = computeSeatWorldPos(subLevel, this.getPlotBreechPos(), this.getInitialOrientation());
            this.setPos(seatPos.x, seatPos.y, seatPos.z);
        }
    }

    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float partialTick) {
        return new Vec3(0.0, 0.0, 0.0);
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        SubLevel subLevel = this.resolveSubLevel();
        if (subLevel != null) {
            Vec3 normal = new Vec3(this.getInitialOrientation().step());
            Vec3 behind = Vec3.atCenterOf(this.getPlotBreechPos()).add(normal.scale(-1.8));
            return subLevel.logicalPose().transformPosition(behind);
        }
        return this.position();
    }

    @Nullable
    @Override
    public LivingEntity getControllingPassenger() {
        return this.getFirstPassenger() instanceof Player player ? player : null;
    }

    public void tryFiringShot() {
        if (!(this.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        UUID id = this.getCannonSubLevelId();
        if (id == null) {
            return;
        }
        SableCannonMount mount = SableCannonRegistry.findBySubLevel(serverLevel, id);
        if (mount == null || mount.lb$getSableCannon() == null) {
            return;
        }
        SableCannonAttachment att = mount.lb$getSableCannon();
        ServerSubLevel subLevel = att.resolveServerSubLevel(serverLevel);
        if (subLevel != null) {
            SableAutocannonFiring.tryManualFire(serverLevel, mount, att, subLevel);
        }
    }

    public void adjustFireRate(int delta) {
        if (!(this.level() instanceof ServerLevel serverLevel) || delta == 0) {
            return;
        }
        UUID id = this.getCannonSubLevelId();
        if (id == null) {
            return;
        }
        SableCannonMount mount = SableCannonRegistry.findBySubLevel(serverLevel, id);
        if (mount == null || mount.lb$getSableCannon() == null) {
            return;
        }
        SableAutocannonFiring.adjustManualFireRate(serverLevel, mount.lb$getSableCannon(), delta);
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.hasUUID("CannonSubLevelId")) {
            this.entityData.set(DATA_SUBLEVEL_ID, Optional.of(tag.getUUID("CannonSubLevelId")));
        }
        if (tag.contains("BreechPos")) {
            this.entityData.set(DATA_BREECH_POS, BlockPos.of(tag.getLong("BreechPos")));
        }
        this.entityData.set(DATA_ORIENTATION, tag.getInt("Orientation"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        UUID id = this.getCannonSubLevelId();
        if (id != null) {
            tag.putUUID("CannonSubLevelId", id);
        }
        tag.putLong("BreechPos", this.getPlotBreechPos().asLong());
        tag.putInt("Orientation", this.entityData.get(DATA_ORIENTATION));
    }
}
