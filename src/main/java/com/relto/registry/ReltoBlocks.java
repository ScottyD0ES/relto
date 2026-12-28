package com.relto.registry;

import com.mojang.serialization.MapCodec;
import com.relto.Relto;
import com.relto.age.AgeState;
import com.relto.age.ReltoSavedData;
import com.relto.gameplay.TribeManager;
import com.relto.world.AgeManager;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Optional;

public final class ReltoBlocks {
	public static final BookstandBlock BOOKSTAND = registerBlock(
		"bookstand",
		props -> new BookstandBlock(props.strength(2.5f, 1200.0f).noOcclusion())
	);

	public static final OfferingShrineBlock OFFERING_SHRINE = registerBlock(
		"offering_shrine",
		props -> new OfferingShrineBlock(props.strength(4.0f, 1200.0f).lightLevel(s -> 9))
	);

	public static final StarFissureBlock STAR_FISSURE = registerBlock(
		"star_fissure",
		props -> new StarFissureBlock(props.strength(-1.0f, 3600000.0f).noCollision().lightLevel(s -> 12))
	);

	public static final BlockEntityType<BookstandBlockEntity> BOOKSTAND_BE = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE,
		Relto.id("bookstand"),
		FabricBlockEntityTypeBuilder.create(BookstandBlockEntity::new, BOOKSTAND).build()
	);

	public static final BlockEntityType<OfferingShrineBlockEntity> OFFERING_SHRINE_BE = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE,
		Relto.id("offering_shrine"),
		FabricBlockEntityTypeBuilder.create(OfferingShrineBlockEntity::new, OFFERING_SHRINE).build()
	);

	private ReltoBlocks() {}

	public static void initialize() {}

	private static <T extends Block> T registerBlock(String name, java.util.function.Function<BlockBehaviour.Properties, T> factory) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, Relto.id(name));
		T block = factory.apply(BlockBehaviour.Properties.of().setId(key));
		return Registry.register(BuiltInRegistries.BLOCK, key, block);
	}

	// =========================================================================
	// BOOKSTAND / PEDESTAL BLOCK & BLOCK ENTITY
	// =========================================================================

	public static final class BookstandBlock extends BaseEntityBlock {
		public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
		public static final BooleanProperty HAS_BOOK = BlockStateProperties.HAS_BOOK;
		public static final net.minecraft.world.level.block.state.properties.IntegerProperty COVER =
			net.minecraft.world.level.block.state.properties.IntegerProperty.create("cover", 0, 15);
		private static final VoxelShape SHAPE = Block.box(2.0, 0.0, 2.0, 14.0, 14.0, 14.0);

		public BookstandBlock(Properties props) {
			super(props);
			registerDefaultState(stateDefinition.any()
				.setValue(FACING, Direction.NORTH)
				.setValue(HAS_BOOK, false)
				.setValue(COVER, 0));
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			builder.add(FACING, HAS_BOOK, COVER);
		}

		@Override
		public BlockState getStateForPlacement(BlockPlaceContext ctx) {
			return defaultBlockState()
				.setValue(FACING, ctx.getHorizontalDirection().getOpposite())
				.setValue(HAS_BOOK, false)
				.setValue(COVER, 0);
		}

		@Override
		protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
			return SHAPE;
		}

		@Override
		public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
			return new BookstandBlockEntity(pos, state);
		}

		public static boolean tryTakeBook(Level level, BlockPos pos, BlockState state, Player player, BookstandBlockEntity be) {
			if (!be.hasBook()) return false;
			if (!level.isClientSide()) {
				ItemStack taken = be.removeBook();
				if (!player.getInventory().add(taken)) {
					Containers.dropItemStack(level, player.getX(), player.getY() + 0.5, player.getZ(), taken);
				}
				level.setBlock(pos, state.setValue(HAS_BOOK, false).setValue(COVER, 0), 3);
				level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.85f, 1.1f);
			}
			return true;
		}

		@Override
		protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
			if (!(level.getBlockEntity(pos) instanceof BookstandBlockEntity be)) return InteractionResult.PASS;
			// Sneak + Use ALWAYS removes the book cleanly, even if holding another item!
			if (be.hasBook() && player.isShiftKeyDown()) {
				tryTakeBook(level, pos, state, player, be);
				return InteractionResult.SUCCESS;
			}
			if (!be.hasBook() && BookDataHelper.isLinkableBook(stack)) {
				if (!level.isClientSide()) {
					ItemStack placed = stack.copyWithCount(1);
					int cover = BookDataHelper.resolveBookCoverIndex(placed);
					be.setBook(placed);
					if (!player.getAbilities().instabuild) {
						stack.shrink(1);
					}
					level.setBlock(pos, state.setValue(HAS_BOOK, true).setValue(COVER, cover), 3);
					level.playSound(null, pos, SoundEvents.BOOK_PUT, SoundSource.BLOCKS, 1.0f, 1.0f);
				}
				return InteractionResult.SUCCESS;
			}
			if (be.hasBook()) {
				if (!level.isClientSide() && player instanceof ServerPlayer sp) {
					AgeManager.openBookFromStack(sp, be.getBook());
				}
				return InteractionResult.SUCCESS;
			}
			return InteractionResult.TRY_WITH_EMPTY_HAND;
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
			if (!(level.getBlockEntity(pos) instanceof BookstandBlockEntity be)) return InteractionResult.PASS;
			if (!be.hasBook()) return InteractionResult.PASS;

			if (player.isShiftKeyDown()) {
				tryTakeBook(level, pos, state, player, be);
				return InteractionResult.SUCCESS;
			}
			if (!level.isClientSide() && player instanceof ServerPlayer sp) {
				AgeManager.openBookFromStack(sp, be.getBook());
			}
			return InteractionResult.SUCCESS;
		}

		@Override
		protected boolean hasAnalogOutputSignal(BlockState state) { return true; }

		@Override
		protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction dir) {
			if (!(level instanceof ServerLevel sl)) return 0;
			if (!(level.getBlockEntity(pos) instanceof BookstandBlockEntity be) || !be.hasBook()) return 0;
			ItemStack book = be.getBook();
			if (book.is(ReltoItems.RELTO_BOOK) || book.is(ReltoItems.OVERWORLD_BOOK)) return 15;
			int ageId = BookDataHelper.getAgeId(book);
			if (ageId <= 0) return 15;
			Optional<AgeState> age = ReltoSavedData.get(sl.getServer()).getAge(ageId);
			if (age.isEmpty() || age.get().isCollapsed()) return 0;
			return Math.max(1, Math.min(15, Math.round((age.get().getStability() / 100.0f) * 15.0f)));
		}

		@Override
		public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource rand) {
			if (!state.getValue(HAS_BOOK)) return;
			if (rand.nextInt(4) == 0 && level.getBlockEntity(pos) instanceof BookstandBlockEntity be && be.hasBook()) {
				ItemStack book = be.getBook();
				boolean mythic = BookDataHelper.getLostAgePreset(book) != com.relto.age.AgeEnums.LostAgePreset.NONE
					|| book.is(ReltoItems.RELTO_BOOK);
				double px = pos.getX() + 0.3 + rand.nextDouble() * 0.4;
				double py = pos.getY() + 0.95 + rand.nextDouble() * 0.25;
				double pz = pos.getZ() + 0.3 + rand.nextDouble() * 0.4;
				level.addParticle(mythic ? ParticleTypes.END_ROD : ParticleTypes.ENCHANT, px, py, pz, 0.0, mythic ? 0.015 : 0.04, 0.0);
			}
		}

		@Override
		public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
			if (!level.isClientSide() && level.getBlockEntity(pos) instanceof BookstandBlockEntity be && be.hasBook()) {
				Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, be.removeBook());
			}
			return super.playerWillDestroy(level, pos, state, player);
		}
	}

	public static final class BookstandBlockEntity extends BlockEntity {
		private ItemStack book = ItemStack.EMPTY;

		public BookstandBlockEntity(BlockPos pos, BlockState state) {
			super(BOOKSTAND_BE, pos, state);
		}

		public boolean hasBook() { return !book.isEmpty(); }
		public ItemStack getBook() { return book; }

		public void setBook(ItemStack stack) {
			this.book = stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1);
			setChanged();
			if (level != null) {
				BlockState cur = getBlockState();
				if (cur.is(BOOKSTAND)) {
					int cover = this.book.isEmpty() ? 0 : BookDataHelper.resolveBookCoverIndex(this.book);
					BlockState updated = cur.setValue(BookstandBlock.HAS_BOOK, !this.book.isEmpty()).setValue(BookstandBlock.COVER, cover);
					if (!updated.equals(cur)) {
						level.setBlock(worldPosition, updated, 3);
					}
				}
				level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
			}
		}

		public ItemStack removeBook() {
			ItemStack out = this.book;
			this.book = ItemStack.EMPTY;
			setChanged();
			if (level != null) {
				level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
			}
			return out;
		}

		@Override
		protected void saveAdditional(ValueOutput out) {
			super.saveAdditional(out);
			if (!book.isEmpty()) {
				out.store("book", ItemStack.OPTIONAL_CODEC, book);
			}
		}

		@Override
		protected void loadAdditional(ValueInput in) {
			super.loadAdditional(in);
			this.book = in.read("book", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
		}

		@Override
		public CompoundTag getUpdateTag(net.minecraft.core.HolderGetter.Provider registries) {
			return saveCustomOnly(registries);
		}

		@Override
		public Packet<ClientGamePacketListener> getUpdatePacket() {
			return ClientboundBlockEntityDataPacket.create(this);
		}
	}

	// =========================================================================
	// OFFERING SHRINE / VILLAGE ALTAR CHEST
	// =========================================================================

	public static final class OfferingShrineBlock extends BaseEntityBlock {
		public OfferingShrineBlock(Properties props) {
			super(props);
		}

		@Override
		public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
			return new OfferingShrineBlockEntity(pos, state);
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
			if (!level.isClientSide() && player instanceof ServerPlayer sp && level.getBlockEntity(pos) instanceof OfferingShrineBlockEntity be) {
				sp.openMenu(be);
			}
			return InteractionResult.SUCCESS;
		}

		@Override
		public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
			if (!level.isClientSide() && level.getBlockEntity(pos) instanceof OfferingShrineBlockEntity be) {
				Containers.dropContents(level, pos, be);
			}
			return super.playerWillDestroy(level, pos, state, player);
		}
	}

	public static final class OfferingShrineBlockEntity extends BlockEntity implements Container, MenuProvider {
		private final NonNullList<ItemStack> items = NonNullList.withSize(27, ItemStack.EMPTY);
		private final ItemStack[] openSnapshot = new ItemStack[27];
		private int tribeId = 0;
		private String tribeName = "Village Shrine";
		private int lastNonEmptyCount = 0;

		public OfferingShrineBlockEntity(BlockPos pos, BlockState state) {
			super(OFFERING_SHRINE_BE, pos, state);
			java.util.Arrays.fill(openSnapshot, ItemStack.EMPTY);
		}

		public void configureTribe(int tribeId, String tribeName) {
			this.tribeId = tribeId;
			this.tribeName = tribeName;
			setChanged();
		}

		public int getTribeId() { return tribeId; }
		public String getTribeName() { return tribeName; }

		public boolean depositTribute(ItemStack tribute) {
			if (tribute.isEmpty()) return false;
			for (int i = 0; i < items.size(); i++) {
				ItemStack cur = items.get(i);
				if (cur.isEmpty()) {
					items.set(i, tribute.copy());
					lastNonEmptyCount = countItems();
					setChanged();
					return true;
				} else if (ItemStack.isSameItemSameComponents(cur, tribute) && cur.getCount() < cur.getMaxStackSize()) {
					int add = Math.min(tribute.getCount(), cur.getMaxStackSize() - cur.getCount());
					cur.grow(add);
					lastNonEmptyCount = countItems();
					setChanged();
					return true;
				}
			}
			return false;
		}

		private int countItems() {
			int total = 0;
			for (ItemStack s : items) total += s.getCount();
			return total;
		}

		@Override
		public void stopOpen(net.minecraft.world.entity.ContainerUser user) {
			if (level instanceof ServerLevel sl && user instanceof ServerPlayer sp) {
				TribeManager.evaluateAndConsumeShrineOfferings(sl, sp, this, openSnapshot);
				lastNonEmptyCount = countItems();
				for (int i = 0; i < items.size(); i++) {
					openSnapshot[i] = items.get(i).copy();
				}
			}
		}

		@Override
		public Component getDisplayName() {
			return Component.literal(tribeName + " — Offering Shrine");
		}

		@Override
		public AbstractContainerMenu createMenu(int syncId, Inventory playerInv, Player player) {
			lastNonEmptyCount = countItems();
			for (int i = 0; i < items.size(); i++) {
				openSnapshot[i] = items.get(i).copy();
			}
			if (level instanceof ServerLevel sl && player instanceof ServerPlayer sp) {
				TribeManager.onShrineOpened(sl, sp, this);
			}
			return ChestMenu.threeRows(syncId, playerInv, this);
		}

		@Override
		public int getContainerSize() { return items.size(); }

		@Override
		public boolean isEmpty() {
			for (ItemStack s : items) if (!s.isEmpty()) return false;
			return true;
		}

		@Override
		public ItemStack getItem(int slot) { return items.get(slot); }

		@Override
		public ItemStack removeItem(int slot, int amount) {
			ItemStack res = ContainerHelper.removeItem(items, slot, amount);
			if (!res.isEmpty()) setChanged();
			return res;
		}

		@Override
		public ItemStack removeItemNoUpdate(int slot) { return ContainerHelper.takeItem(items, slot); }

		@Override
		public void setItem(int slot, ItemStack stack) {
			items.set(slot, stack);
			setChanged();
		}

		@Override
		public boolean stillValid(Player player) {
			return Container.stillValidBlockEntity(this, player);
		}

		@Override
		public void clearContent() { items.clear(); setChanged(); }

		@Override
		protected void saveAdditional(ValueOutput out) {
			super.saveAdditional(out);
			ContainerHelper.saveAllItems(out, items);
			out.putInt("tribe_id", tribeId);
			out.putString("tribe_name", tribeName);
		}

		@Override
		protected void loadAdditional(ValueInput in) {
			super.loadAdditional(in);
			items.clear();
			ContainerHelper.loadAllItems(in, items);
			tribeId = in.getIntOr("tribe_id", 0);
			tribeName = in.getStringOr("tribe_name", "Village Shrine");
			lastNonEmptyCount = countItems();
		}
	}

	// =========================================================================
	// STAR FISSURE BLOCK (Riven Void Rift)
	// =========================================================================

	public static final class StarFissureBlock extends Block {
		public StarFissureBlock(Properties props) {
			super(props);
		}

		@Override
		protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier applier, boolean flag) {
			if (!level.isClientSide() && entity instanceof ServerPlayer sp) {
				AgeManager.castThroughStarFissure(sp);
			}
		}

		@Override
		public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
			if (random.nextInt(2) == 0) {
				level.addParticle(
					ParticleTypes.END_ROD,
					pos.getX() + random.nextDouble(),
					pos.getY() + 0.6 + random.nextDouble() * 1.4,
					pos.getZ() + random.nextDouble(),
					(random.nextDouble() - 0.5) * 0.04,
					0.06 + random.nextDouble() * 0.08,
					(random.nextDouble() - 0.5) * 0.04
				);
			}
		}
	}
}
