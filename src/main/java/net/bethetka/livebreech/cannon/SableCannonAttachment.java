package net.bethetka.livebreech.cannon;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.physics.constraint.GenericConstraintHandle;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Quaterniondc;
import org.joml.Vector3d;
import org.joml.Vector3dc;
import rbasamoyai.createbigcannons.cannon_control.cannon_types.CBCCannonContraptionTypes;
import rbasamoyai.createbigcannons.cannon_control.cannon_types.ICannonContraptionType;

public class SableCannonAttachment {

    public static final String NBT_KEY = "livebreech";

    private final UUID subLevelId;
    private final SableCannonKind kind;
    private final Direction initialOrientation;
    private final BlockPos plotAnchor;
    private final BlockPos plotStartPos;
    private final int initialBlockCount;
    private final float weightForStress;
    @Nullable
    private final ResourceLocation materialId;
    private boolean hasWeldedPenalty;
    private boolean dropMortar;
    private boolean handleAutocannon;

    private boolean hasFired;
    private int mortarDelay;
    private ItemStack cachedMortarRound = ItemStack.EMPTY;
    private int autocannonFirePower;

    // Synced display stats for client goggles / mount UI
    private int displayMaxSafeCharges;
    private int displayAutocannonRpm;

    // Server-only transient physics & seat state
    @Nullable
    private GenericConstraintHandle constraint;
    @Nullable
    private UUID activeConstraintParentId;
    @Nullable
    private UUID parentSubLevelId;
    @Nullable
    private UUID seatEntityUuid;
    private int missingTicks;

    public SableCannonAttachment(
            UUID subLevelId,
            SableCannonKind kind,
            Direction initialOrientation,
            BlockPos plotAnchor,
            BlockPos plotStartPos,
            int initialBlockCount,
            float weightForStress,
            @Nullable ResourceLocation materialId,
            boolean hasWeldedPenalty,
            boolean dropMortar
    ) {
        this.subLevelId = subLevelId;
        this.kind = kind;
        this.initialOrientation = initialOrientation;
        this.plotAnchor = plotAnchor.immutable();
        this.plotStartPos = plotStartPos.immutable();
        this.initialBlockCount = initialBlockCount;
        this.weightForStress = weightForStress;
        this.materialId = materialId;
        this.hasWeldedPenalty = hasWeldedPenalty;
        this.dropMortar = dropMortar;
    }

    /**
     * Creates a migrated copy pointing to a new SubLevel / plot coordinates / orientation
     * (e.g. when a cannon SubLevel is merged into another SubLevel via slime glue or split off),
     * preserving all persistent & runtime cannon state while clearing the old physics constraint.
     */
    public SableCannonAttachment withMigratedSubLevel(
            UUID newSubLevelId,
            Direction newInitialOrientation,
            BlockPos newPlotAnchor,
            BlockPos newPlotStartPos
    ) {
        SableCannonAttachment copy = new SableCannonAttachment(
                newSubLevelId,
                this.kind,
                newInitialOrientation,
                newPlotAnchor,
                newPlotStartPos,
                this.initialBlockCount,
                this.weightForStress,
                this.materialId,
                this.hasWeldedPenalty,
                this.dropMortar
        );
        copy.handleAutocannon = this.handleAutocannon;
        copy.hasFired = this.hasFired;
        copy.mortarDelay = this.mortarDelay;
        copy.cachedMortarRound = this.cachedMortarRound.copy();
        copy.autocannonFirePower = this.autocannonFirePower;
        copy.displayMaxSafeCharges = this.displayMaxSafeCharges;
        copy.displayAutocannonRpm = this.displayAutocannonRpm;
        copy.parentSubLevelId = this.parentSubLevelId;
        copy.seatEntityUuid = this.seatEntityUuid;
        return copy;
    }

    public UUID getSubLevelId() {
        return this.subLevelId;
    }

    public SableCannonKind getKind() {
        return this.kind;
    }

    public Direction getInitialOrientation() {
        return this.initialOrientation;
    }

    public BlockPos getPlotAnchor() {
        return this.plotAnchor;
    }

    public BlockPos getPlotStartPos() {
        return this.plotStartPos;
    }

    public BlockPos getPlotBreechPos() {
        if (this.kind == SableCannonKind.BIG_CANNON) {
            return this.plotStartPos.relative(this.initialOrientation.getOpposite());
        }
        return this.plotStartPos;
    }

    public int getInitialBlockCount() {
        return this.initialBlockCount;
    }

    public float getWeightForStress() {
        return this.weightForStress;
    }

    @Nullable
    public ResourceLocation getMaterialId() {
        return this.materialId;
    }

    public boolean hasWeldedPenalty() {
        return this.hasWeldedPenalty;
    }

    public boolean isDropMortar() {
        return this.dropMortar;
    }

    public void setDropMortar(boolean dropMortar) {
        this.dropMortar = dropMortar;
    }

    public boolean isHandleAutocannon() {
        return this.kind == SableCannonKind.AUTOCANNON && this.handleAutocannon;
    }

    public void setHandleAutocannon(boolean handleAutocannon) {
        this.handleAutocannon = handleAutocannon;
    }

    public float getRotationCoefficient() {
        return this.weightForStress > 0.0f ? Math.max(1.0f / this.weightForStress, 0.1f) : 0.1f;
    }

    @Nullable
    public UUID getSeatEntityUuid() {
        return this.seatEntityUuid;
    }

    public void setSeatEntityUuid(@Nullable UUID seatEntityUuid) {
        this.seatEntityUuid = seatEntityUuid;
    }

    public void discardSeat(ServerLevel level) {
        if (this.seatEntityUuid != null) {
            net.minecraft.world.entity.Entity e = level.getEntity(this.seatEntityUuid);
            if (e != null) {
                e.ejectPassengers();
                e.discard();
            }
            this.seatEntityUuid = null;
        }
    }

    public boolean hasFired() {
        return this.hasFired;
    }

    public void setHasFired(boolean hasFired) {
        this.hasFired = hasFired;
    }

    public int getMortarDelay() {
        return this.mortarDelay;
    }

    public void setMortarDelay(int mortarDelay) {
        this.mortarDelay = mortarDelay;
    }

    public ItemStack getCachedMortarRound() {
        return this.cachedMortarRound;
    }

    public void setCachedMortarRound(ItemStack stack) {
        this.cachedMortarRound = stack == null ? ItemStack.EMPTY : stack;
    }

    public int getAutocannonFirePower() {
        return this.autocannonFirePower;
    }

    public void setAutocannonFirePower(int power) {
        this.autocannonFirePower = power;
    }

    public int getDisplayMaxSafeCharges() {
        return this.displayMaxSafeCharges;
    }

    public void setDisplayMaxSafeCharges(int val) {
        this.displayMaxSafeCharges = val;
    }

    public int getDisplayAutocannonRpm() {
        return this.displayAutocannonRpm;
    }

    public void setDisplayAutocannonRpm(int val) {
        this.displayAutocannonRpm = val;
    }

    @Nullable
    public GenericConstraintHandle getConstraint() {
        return this.constraint;
    }

    public void setConstraint(@Nullable GenericConstraintHandle constraint) {
        this.constraint = constraint;
    }

    @Nullable
    public UUID getActiveConstraintParentId() {
        return this.activeConstraintParentId;
    }

    public void setActiveConstraintParentId(@Nullable UUID activeConstraintParentId) {
        this.activeConstraintParentId = activeConstraintParentId;
    }

    @Nullable
    public UUID getParentSubLevelId() {
        return this.parentSubLevelId;
    }

    public void setParentSubLevelId(@Nullable UUID parentSubLevelId) {
        this.parentSubLevelId = parentSubLevelId;
    }

    public int getMissingTicks() {
        return this.missingTicks;
    }

    public void incrementMissingTicks() {
        this.missingTicks++;
    }

    public void resetMissingTicks() {
        this.missingTicks = 0;
    }

    public void releaseConstraint() {
        if (this.constraint != null) {
            if (this.constraint.isValid()) {
                this.constraint.remove();
            }
            this.constraint = null;
        }
        this.activeConstraintParentId = null;
    }

    @Nullable
    public ServerSubLevel resolveServerSubLevel(ServerLevel level) {
        ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container == null) {
            return null;
        }
        SubLevel sub = container.getSubLevel(this.subLevelId);
        return sub instanceof ServerSubLevel serverSub && !serverSub.isRemoved() ? serverSub : null;
    }

    @Nullable
    public SubLevel resolveSubLevel(Level level) {
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container == null) {
            return null;
        }
        SubLevel sub = container.getSubLevel(this.subLevelId);
        return sub != null && !sub.isRemoved() ? sub : null;
    }

    public boolean isWaitingToLoad(ServerLevel level) {
        ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container == null) {
            return false;
        }
        return container.getHoldingChunkMap().getHoldingSubLevel(this.subLevelId) != null;
    }

    /**
     * Computes local orientation quaternion matching CBC's yaw & pitch convention.
     */
    public Quaterniond computeLocalOrientation(float yawDeg, float pitchDeg) {
        Direction dir = this.initialOrientation;
        float initialYaw = dir.toYRot();
        float deltaYawDeg = yawDeg - initialYaw;

        boolean positive = dir.getAxisDirection() == Direction.AxisDirection.POSITIVE;
        boolean axisX = dir.getAxis() == Direction.Axis.X;
        float sgn = (positive == axisX) ? 1.0f : -1.0f;

        Quaterniond qYaw = new Quaterniond().rotateY(Math.toRadians(-deltaYawDeg));
        Quaterniond qPitch = new Quaterniond();
        double pitchRad = Math.toRadians(pitchDeg * sgn);
        if (axisX) {
            qPitch.rotateZ(pitchRad);
        } else {
            qPitch.rotateX(pitchRad);
        }
        return qYaw.mul(qPitch);
    }

    /**
     * Computes target world-space orientation and CoM world-space position for the cannon SubLevel
     * so that plotAnchor.getCenter() sits at mountAssemblyPos.getCenter() (transformed through parent SubLevel if any).
     */
    public TargetPose computeTargetWorldPose(ServerLevel level, BlockPos mountAssemblyPos, float yawDeg, float pitchDeg, ServerSubLevel cannonSubLevel) {
        Quaterniond localQuat = this.computeLocalOrientation(yawDeg, pitchDeg);
        SubLevel parent = Sable.HELPER.getContaining(level, mountAssemblyPos);

        Vector3d pivotWorld = new Vector3d(
                mountAssemblyPos.getX() + 0.5,
                mountAssemblyPos.getY() + 0.5,
                mountAssemblyPos.getZ() + 0.5
        );
        Quaterniond worldQuat = new Quaterniond(localQuat);

        if (parent != null && !parent.isRemoved() && !parent.getUniqueId().equals(cannonSubLevel.getUniqueId())) {
            Pose3dc parentPose = parent.logicalPose();
            parentPose.transformPosition(pivotWorld);
            worldQuat = new Quaterniond(parentPose.orientation()).mul(localQuat);
        }

        Vector3dc com = cannonSubLevel.logicalPose().rotationPoint();
        Vector3d anchorOffsetFromCom = new Vector3d(
                this.plotAnchor.getX() + 0.5 - com.x(),
                this.plotAnchor.getY() + 0.5 - com.y(),
                this.plotAnchor.getZ() + 0.5 - com.z()
        );
        worldQuat.transform(anchorOffsetFromCom);
        Vector3d targetComWorldPos = new Vector3d(pivotWorld).sub(anchorOffsetFromCom);

        return new TargetPose(targetComWorldPos, worldQuat, localQuat, pivotWorld, parent instanceof ServerSubLevel s ? s : null);
    }

    public Vec3 plotToWorld(SubLevel subLevel, Vec3 plotPos) {
        return subLevel.logicalPose().transformPosition(plotPos);
    }

    public Vec3 localDirToWorld(SubLevel subLevel, Vec3 localDir) {
        return subLevel.logicalPose().transformNormal(localDir).normalize();
    }

    public ICannonContraptionType getCannonContraptionType() {
        return switch (this.kind) {
            case BIG_CANNON -> this.dropMortar ? CBCCannonContraptionTypes.DROP_MORTAR : CBCCannonContraptionTypes.BIG_CANNON;
            case AUTOCANNON -> this.handleAutocannon ? CBCCannonContraptionTypes.HANDLE_AUTOCANNON : CBCCannonContraptionTypes.AUTOCANNON;
            case MEDIUM_CANNON -> SableMediumCannonBridge.getMediumCannonTypeOrFallback();
        };
    }

    public CompoundTag write(HolderLookup.Provider registries, boolean clientPacket) {
        CompoundTag tag = new CompoundTag();
        tag.putUUID("SubLevelId", this.subLevelId);
        tag.putString("Kind", this.kind.getSerializedName());
        tag.putString("InitialOrientation", this.initialOrientation.getSerializedName());
        tag.putLong("PlotAnchor", this.plotAnchor.asLong());
        tag.putLong("PlotStartPos", this.plotStartPos.asLong());
        tag.putInt("InitialBlockCount", this.initialBlockCount);
        tag.putFloat("WeightForStress", this.weightForStress);
        if (this.materialId != null) {
            tag.putString("MaterialId", this.materialId.toString());
        }
        if (this.hasWeldedPenalty) {
            tag.putBoolean("WeldedPenalty", true);
        }
        if (this.dropMortar) {
            tag.putBoolean("DropMortar", true);
        }
        if (this.handleAutocannon) {
            tag.putBoolean("HandleAutocannon", true);
        }
        if (this.hasFired) {
            tag.putBoolean("HasFired", true);
        }
        if (this.mortarDelay > 0) {
            tag.putInt("MortarDelay", this.mortarDelay);
        }
        if (!clientPacket && !this.cachedMortarRound.isEmpty()) {
            tag.put("CachedMortarRound", this.cachedMortarRound.saveOptional(registries));
        }
        if (this.autocannonFirePower > 0) {
            tag.putInt("AutocannonFirePower", this.autocannonFirePower);
        }
        if (this.parentSubLevelId != null) {
            tag.putUUID("ParentSubLevelId", this.parentSubLevelId);
        }
        tag.putInt("DisplayMaxSafeCharges", this.displayMaxSafeCharges);
        tag.putInt("DisplayAutocannonRpm", this.displayAutocannonRpm);
        return tag;
    }

    @Nullable
    public static SableCannonAttachment read(CompoundTag tag, HolderLookup.Provider registries) {
        if (!tag.hasUUID("SubLevelId")) {
            return null;
        }
        UUID id = tag.getUUID("SubLevelId");
        SableCannonKind kind = SableCannonKind.byName(tag.getString("Kind"));
        if (kind == null) {
            return null;
        }
        Direction dir = Direction.byName(tag.getString("InitialOrientation"));
        if (dir == null) {
            dir = Direction.NORTH;
        }
        BlockPos anchor = BlockPos.of(tag.getLong("PlotAnchor"));
        BlockPos start = BlockPos.of(tag.getLong("PlotStartPos"));
        int blockCount = tag.getInt("InitialBlockCount");
        float weight = tag.getFloat("WeightForStress");
        ResourceLocation matId = tag.contains("MaterialId") ? ResourceLocation.tryParse(tag.getString("MaterialId")) : null;
        boolean welded = tag.getBoolean("WeldedPenalty");
        boolean dropMortar = tag.getBoolean("DropMortar");

        SableCannonAttachment att = new SableCannonAttachment(id, kind, dir, anchor, start, blockCount, weight, matId, welded, dropMortar);
        att.handleAutocannon = tag.getBoolean("HandleAutocannon");
        att.hasFired = tag.getBoolean("HasFired");
        att.mortarDelay = Math.max(0, tag.getInt("MortarDelay"));
        if (tag.contains("CachedMortarRound")) {
            att.cachedMortarRound = ItemStack.parseOptional(registries, tag.getCompound("CachedMortarRound"));
        }
        att.autocannonFirePower = tag.getInt("AutocannonFirePower");
        if (tag.hasUUID("ParentSubLevelId")) {
            att.parentSubLevelId = tag.getUUID("ParentSubLevelId");
        }
        att.displayMaxSafeCharges = tag.getInt("DisplayMaxSafeCharges");
        att.displayAutocannonRpm = tag.getInt("DisplayAutocannonRpm");
        return att;
    }

    public record TargetPose(
            Vector3d targetComWorldPos,
            Quaterniond targetWorldOrientation,
            Quaterniond localOrientation,
            Vector3d worldPivotPos,
            @Nullable ServerSubLevel parentSubLevel
    ) {
        public Vector3dc comPos() {
            return this.targetComWorldPos;
        }

        public Quaterniondc worldOrientation() {
            return this.targetWorldOrientation;
        }
    }
}
