package com.nstut.firstworks;

import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.block.material.Material;
import net.minecraft.world.IBlockAccess;
import net.minecraft.util.math.BlockPos;
import net.minecraft.item.ItemFlintAndSteel;
import net.minecraft.block.state.IBlockState;
import net.minecraft.block.BlockTallGrass;
import net.minecraft.block.BlockDoublePlant;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.block.Block;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraft.util.ResourceLocation;

@Mod(modid = "firstworks", name = "Firstworks", acceptedMinecraftVersions = "[1.12.2]", useMetadata = true)
@Mod.EventBusSubscriber(modid = "firstworks")
public final class Firstworks {
    static final Item CLAY_BUCKET = new ClayBucket(false);
    static final Item WATER_CLAY_BUCKET = new ClayBucket(true).setContainerItem(CLAY_BUCKET);

    public Firstworks() {
        if (net.minecraftforge.fml.common.Loader.isModLoaded("kubejs"))
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(new WoodBindings());
    }

    @Mod.EventHandler
    public void preInit(net.minecraftforge.fml.common.event.FMLPreInitializationEvent event) {
        PortSettings.load(event.getModConfigurationDirectory().toPath());
        ToolTypes.load(event.getModConfigurationDirectory().toPath());
        Foundry.load(event.getModConfigurationDirectory().toPath(), CopperSupply.active.raw);
        AnimalProfiles profiles = new AnimalProfiles();
        java.io.File directory = new java.io.File(event.getModConfigurationDirectory(), AnimalProfiles.PATH);
        java.io.File[] files = directory.listFiles(file -> file.isFile() && file.getName().endsWith(".json"));
        if (files != null) {
            java.util.Arrays.sort(files);
            for (java.io.File file : files)
                profiles.read(file.getName(), () -> java.nio.file.Files.newBufferedReader(file.toPath()));
        }
        AnimalProfiles.active = profiles;
        CoolingProfiles cooling = new CoolingProfiles();
        java.io.File coolingDirectory = new java.io.File(event.getModConfigurationDirectory(), CoolingProfiles.PATH);
        java.io.File[] coolingFiles = coolingDirectory.listFiles(file -> file.isFile() && file.getName().endsWith(".json"));
        if (coolingFiles != null) {
            java.util.Arrays.sort(coolingFiles);
            for (java.io.File file : coolingFiles)
                cooling.read(file.getName(), () -> java.nio.file.Files.newBufferedReader(file.toPath()));
        }
        CoolingProfiles.active = cooling;
        ScriptHooks.enabled = net.minecraftforge.fml.common.Loader.isModLoaded("kubejs");
        HeldWork.register();
        LegacyProcesses.active = new LegacyProcesses(new java.io.File(event.getModConfigurationDirectory(), "firstworks/processing"));
    }

    @Mod.EventHandler
    public void init(net.minecraftforge.fml.common.event.FMLInitializationEvent event) {
        CreativeGroup.assignItems();
        WoodCompatibility.registerBackports();
        CopperSupply copper = CopperSupply.active;
        copper.validate(id -> {
            ResourceLocation key = new ResourceLocation(id);
            if (!ForgeRegistries.ITEMS.containsKey(key)) return false;
            if (ForgeRegistries.ITEMS.getValue(key).getHasSubtypes())
                throw new IllegalStateException("Copper requires a standalone item ID, not metadata variants of " + id);
            return true;
        });
        COPPER_ARMOR.setRepairItem(new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation(copper.ingot))));
        PrimitiveTools.COPPER.setRepairItem(new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation(copper.ingot))));
        if (copper.generateOre)
            net.minecraftforge.fml.common.registry.GameRegistry.registerWorldGenerator(new CopperOre.Generator(), 0);
        net.minecraftforge.oredict.OreDictionary.registerOre("string", TWINE);
        if (CopperSupply.active.registers("copper_ingot"))
            net.minecraftforge.oredict.OreDictionary.registerOre("ingotCopper", COPPER_INGOT);
        if (CopperSupply.active.registers("copper_ore"))
            net.minecraftforge.oredict.OreDictionary.registerOre("oreCopper", COPPER_ORE);
        LegacyCooking.applyMasonry(PortSettings.active, net.minecraft.item.crafting.FurnaceRecipes.instance().getSmeltingList());
        LegacyProcesses.active.validateOutputs();
    }

    @Mod.EventHandler
    public void postInit(net.minecraftforge.fml.common.event.FMLPostInitializationEvent event) {
        LegacyCooking.registerSmelting();
    }

    private static final Item PLANT = new Item();
    // Legacy ItemStack breaks at damage > maxDamage.
    private static final Item BONE = PrimitiveTools.knife(PrimitiveTools.BONE, -2F);
    static final Item COPPER_INGOT = new Item();
    static final Item RAW_COPPER = new Item();
    static final Block COPPER_ORE = new CopperOre();
    private static final Item FLINT = PrimitiveTools.knife(PrimitiveTools.FLINT, -1.8F);
    private static final Item FIBRE = new Item();
    private static final Item TWINE = new Item();
    private static final Item SPINDLE = new HandSpindle();

    static final ResinTap COLLECTOR = new ResinTap();
    static final ResinScar SCAR = new ResinScar();
    private static final net.minecraft.item.ItemArmor.ArmorMaterial COPPER_ARMOR =
            net.minecraftforge.common.util.EnumHelper.addArmorMaterial("FIRSTWORKS_COPPER", "firstworks:copper", 11,
                    new int[]{1,4,5,2}, 9, net.minecraft.init.SoundEvents.ITEM_ARMOR_EQUIP_IRON, 0);
    private static final Item COPPER = PrimitiveTools.knife(PrimitiveTools.COPPER, -1.8F);
    static final Smoker SMOKER = new Smoker();
    static final Campfire CAMPFIRE = new Campfire();
    static final CastingBlock CRUCIBLE = new CastingBlock("crucible");
    static final CastingBlock CASTING_MOLD = new CastingBlock("casting_mold");
    static final CastingBlock CASTING_CHANNEL = new CastingBlock("casting_channel");
    static final CastingBlock POURING_SPOUT = new CastingBlock("pouring_spout");
    static final TuyereBlock TUYERE = new TuyereBlock();
    static final CharcoalPile PILE = new CharcoalPile();
    private static final StandingTorch TORCH = new StandingTorch();
    private static final java.util.List<Block> DYED_PLASTER = new java.util.ArrayList<>();
    private static final Block PLASTER = new Block(Material.ROCK) {{ setSoundType(SoundBank.MASONRY); }}.setHardness(.75F).setResistance(1.25F)
            .setTranslationKey("firstworks.plaster_block").setRegistryName("firstworks", "plaster_block");

    @SubscribeEvent
    public static void sounds(RegistryEvent.Register<net.minecraft.util.SoundEvent> event) {
        SoundBank.init();
        FirstworksSounds.register(event.getRegistry());
    }

    @SubscribeEvent
    public static void blocks(RegistryEvent.Register<Block> event) {
        for (String name : ManualData.DYED_PLASTER) {
            Block block = new Block(Material.ROCK) {{ setSoundType(SoundBank.MASONRY); }}
                    .setHardness(.75F).setResistance(1.25F).setTranslationKey("firstworks." + name)
                    .setRegistryName("firstworks", name);
            block.setHarvestLevel("pickaxe", 0);
            DYED_PLASTER.add(block);
            event.getRegistry().register(block);
        }
        PLASTER.setHarvestLevel("pickaxe", 0);
        event.getRegistry().register(PLASTER);
        if (CopperSupply.active.registers("copper_ore"))
            event.getRegistry().register(COPPER_ORE);
        event.getRegistry().register(COLLECTOR);
        net.minecraftforge.fml.common.registry.GameRegistry.registerTileEntity(ResinTap.Cup.class, COLLECTOR.getRegistryName());
        event.getRegistry().register(SCAR);
        event.getRegistry().register(TORCH);
        event.getRegistry().register(CRUCIBLE);
        event.getRegistry().register(CASTING_MOLD);
        event.getRegistry().register(CASTING_CHANNEL);
        event.getRegistry().register(POURING_SPOUT);
        event.getRegistry().register(TUYERE);
        event.getRegistry().register(PILE);
        event.getRegistry().register(SMOKER);
        net.minecraftforge.fml.common.registry.GameRegistry.registerTileEntity(SmokerEntity.class, SMOKER.getRegistryName());
        event.getRegistry().register(CAMPFIRE);
        net.minecraftforge.fml.common.registry.GameRegistry.registerTileEntity(CampfireEntity.class, CAMPFIRE.getRegistryName());
    }

    @SubscribeEvent
    public static void register(RegistryEvent.Register<Item> event) {
        if (CopperSupply.active.registers("copper_ore"))
            event.getRegistry().register(new ItemBlock(COPPER_ORE).setRegistryName(COPPER_ORE.getRegistryName()));
        registerTool(event, "copper_knife", COPPER);
        registerTool(event, "resin_tap", ResinScar.TAP);
        event.getRegistry().register(new ItemBlock(SMOKER).setRegistryName(SMOKER.getRegistryName()));
        event.getRegistry().register(new ItemBlock(CAMPFIRE).setRegistryName(CAMPFIRE.getRegistryName()));
        event.getRegistry().register(new ItemBlock(PILE).setRegistryName(PILE.getRegistryName()));
        event.getRegistry().register(new ItemBlock(TORCH).setRegistryName(TORCH.getRegistryName()));
        for (Block block : DYED_PLASTER)
            event.getRegistry().register(new ItemBlock(block).setRegistryName(block.getRegistryName()));
        event.getRegistry().register(new ItemBlock(PLASTER).setRegistryName(PLASTER.getRegistryName()));
        for (String id : Materials.IDS) {
            if (!CopperSupply.active.registers(id)) continue;
            Item item;
            switch (id) {
                case "crucible": item = new ItemBlock(CRUCIBLE); break;
                case "casting_mold": item = new ItemBlock(CASTING_MOLD); break;
                case "casting_channel": item = new ItemBlock(CASTING_CHANNEL); break;
                case "pouring_spout": item = new ItemBlock(POURING_SPOUT); break;
                case "tuyere": item = new ItemBlock(TUYERE); break;
                case "tree_bark": item = new BarkItem(); break;
                case "raw_fleece":
                case "clean_wool": item = new CreativeGroup.MaterialItem(); break;
                case "raw_copper": item = RAW_COPPER; break;
                case "copper_ingot": item = COPPER_INGOT; break;
                case "plant_fibre": item = PLANT; break;
                case "retted_fibre": item = FIBRE; break;
                case "twine": item = TWINE; break;
                default: item = new Item();
            }
            event.getRegistry().register(item.setTranslationKey("firstworks." + id)
                    .setRegistryName("firstworks", id));
            WoodCompatibility.registerMaterial(id, item);
        }
        PrimitiveTools.register((id, item) -> registerTool(event, id, item), "bone", PrimitiveTools.BONE);
        PrimitiveTools.register((id, item) -> registerTool(event, id, item), "copper", PrimitiveTools.COPPER);
        for (net.minecraft.inventory.EntityEquipmentSlot slot : net.minecraft.inventory.EntityEquipmentSlot.values()) {
            if (slot.getSlotType() == net.minecraft.inventory.EntityEquipmentSlot.Type.ARMOR)
                registerTool(event, "copper_" + new String[]{"boots","leggings","chestplate","helmet"}[slot.getIndex()],
                        slot == net.minecraft.inventory.EntityEquipmentSlot.LEGS || slot == net.minecraft.inventory.EntityEquipmentSlot.FEET
                                ? new CopperLegArmor(COPPER_ARMOR, slot)
                                : new net.minecraft.item.ItemArmor(COPPER_ARMOR, 0, slot));
        }
        PrimitiveTools.register((id, item) -> registerTool(event, id, item), "flint", PrimitiveTools.FLINT);
        registerTool(event, "clay_bucket", CLAY_BUCKET);
        registerTool(event, "water_clay_bucket", WATER_CLAY_BUCKET);
        registerTool(event, "fire_starter", new ItemFlintAndSteel().setMaxDamage(3));
        registerTool(event, "bone_knife", BONE);
        registerTool(event, "flint_knife", FLINT);
        registerTool(event, "copper_tongs", new TongsItem().setMaxStackSize(1).setMaxDamage(191));
        for (ToolTypes.Tool tool : ToolTypes.all())
            registerTool(event, tool.id, tool.spindle() ? new HandSpindle(tool.durability, tool.scale)
                    : tool.kind.equals("tongs") ? new TongsItem().setMaxStackSize(1).setMaxDamage(tool.durability - 1)
                    : new Item().setMaxStackSize(1).setMaxDamage(tool.durability - 1));
        registerTool(event, "primitive_tongs", new TongsItem().setMaxStackSize(1).setMaxDamage(63));
        registerTool(event, "copper_spindle", new HandSpindle(true));
        registerTool(event, "copper_hammer", new Item().setMaxStackSize(1).setMaxDamage(383));
        registerTool(event, "copper_shears", new net.minecraft.item.ItemShears().setMaxDamage(127));
        registerTool(event, "stone_hammer", new Item().setMaxStackSize(1).setMaxDamage(191));
        event.getRegistry().register(SPINDLE.setTranslationKey("firstworks.hand_spindle")
                .setRegistryName("firstworks", "hand_spindle"));
    }

    private static void registerTool(RegistryEvent.Register<Item> event, String id, Item item) {
        event.getRegistry().register(item.setTranslationKey("firstworks." + id).setRegistryName("firstworks", id));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void harvest(BlockEvent.BreakEvent event) {
        if (event.isCanceled() || event.getWorld().isRemote || event.getPlayer().isCreative()) return;
        int amount = fibreCount(event.getState(), event.getWorld(), event.getPos());
        if (amount == 0) return;
        ItemStack held = event.getPlayer().getHeldItemMainhand();
        boolean knife = held.getItem() == BONE || held.getItem() == FLINT || held.getItem() == COPPER;
        if (!FibreHarvest.succeeds(knife, event.getWorld().rand::nextDouble)) return;
        Block.spawnAsEntity(event.getWorld(), event.getPos(),
                new ItemStack(PLANT, amount));
        if (knife) held.damageItem(1, event.getPlayer());
    }

    static int fibreCount(IBlockState state, IBlockAccess world, BlockPos pos) {
        if (state.getBlock() == Blocks.TALLGRASS) {
            if (state.getValue(BlockTallGrass.TYPE)
                    == BlockTallGrass.EnumType.DEAD_BUSH) return 0;
            return 1;
        } else if (state.getBlock() == Blocks.DOUBLE_PLANT) {
            BlockDoublePlant.EnumPlantType type = state.getActualState(world, pos).getValue(BlockDoublePlant.VARIANT);
            if (type != BlockDoublePlant.EnumPlantType.GRASS
                    && type != BlockDoublePlant.EnumPlantType.FERN) return 0;
            return 2;
        } else return 0;
    }

    @Mod.EventBusSubscriber(modid = "firstworks", value = Side.CLIENT)
    public static final class Client {
        @SubscribeEvent
        public static void models(ModelRegistryEvent event) {
            ModelLoader.setCustomModelResourceLocation(SPINDLE, 0,
                    new ModelResourceLocation(SPINDLE.getRegistryName(), "inventory"));
            ModelLoader.setCustomStateMapper(Tannin.block,
                    new net.minecraft.client.renderer.block.statemap.StateMap.Builder()
                            .ignore(net.minecraftforge.fluids.BlockFluidBase.LEVEL).build());
            for (ResourceLocation id : ScriptWood.blocks.keySet())
                ModelLoader.setCustomModelResourceLocation(ForgeRegistries.ITEMS.getValue(id), 0,
                        new ModelResourceLocation(id, "inventory"));
            for (String id : ToolTypes.animated())
                ForgeRegistries.ITEMS.getValue(new ResourceLocation("firstworks", id)).addPropertyOverride(new net.minecraft.util.ResourceLocation("firstworks", "spinning"),
                    (stack, world, user) -> user != null && user.isHandActive() && user.getActiveItemStack() == stack
                            ? SpindleFrame.property(user.getItemInUseMaxCount()) : 0F);
            StationRenderer.register(SPINDLE);
            for (ToolTypes.Tool tool : ToolTypes.all()) registerModels(new String[]{tool.id});
            registerModels(BarrelData.BLOCKS);
            registerModels(ManualData.BLOCKS);
            registerModels(LoomData.BLOCKS);
            registerModels(HeatStation.NAMES);
            for (String wood : Materials.WOODS) registerModels(new String[]{"stripped_" + wood + "_log"});
            registerModels(new String[]{"basket"});
            registerModels(ManualData.DYED_PLASTER);
            registerModels(new String[]{"plaster_block", "standing_torch", "campfire", "smoker", "charcoal_pile", "copper_ore", "copper_knife"});
            registerModels(Materials.MODEL_IDS);
        }

        private static void registerModels(String[] ids) {
            for (String id : ids) {
                if (!CopperSupply.active.registers(id)) continue;
                ResourceLocation key = new ResourceLocation("firstworks", id);
                ModelLoader.setCustomModelResourceLocation(ForgeRegistries.ITEMS.getValue(key), 0,
                        new ModelResourceLocation(key, "inventory"));
            }
        }
    }

    public static final class CopperIngredient implements net.minecraftforge.common.crafting.IIngredientFactory {
        @Override
        public net.minecraft.item.crafting.Ingredient parse(net.minecraftforge.common.crafting.JsonContext context,
                                                           com.google.gson.JsonObject json) {
            return net.minecraft.item.crafting.Ingredient.fromItems(ForgeRegistries.ITEMS.getValue(
                    new ResourceLocation(CopperSupply.active.ingot)));
        }
    }

    // Vanilla skips block use when sneaking with a nonempty hand. Only opt in existing workshop actions.
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void sneakUse(net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickBlock event) {
        if (event.isCanceled() || event.getUseBlock() != net.minecraftforge.fml.common.eventhandler.Event.Result.DEFAULT
                || !event.getEntityPlayer().isSneaking()) return;
        ItemStack held = event.getItemStack();
        Object tile = event.getWorld().getTileEntity(event.getPos());
        boolean allow = false;
        if (tile instanceof HeatStationEntity) {
            HeatInventory.Station kind = HeatStation.kind(event.getWorld().getBlockState(event.getPos()));
            if (kind == null || event.getHand() != net.minecraft.util.EnumHand.MAIN_HAND) return;
            ItemStack off = event.getEntityPlayer().getHeldItemOffhand();
            allow = ((HeatStationEntity) tile).slots.sneakUse(kind, held, HotItems.protects(off),
                    WorkshopItems.tagged(held, "hammers"), WorkshopItems.tagged(off, "hammers"));
        } else if (tile instanceof WorkshopBarrelEntity) {
            WorkshopBarrelEntity barrel = (WorkshopBarrelEntity) tile;
            allow = !barrel.locked() && barrel.slots.accept(held, 1, true) == 1;
        } else if (tile instanceof ManualStationEntity) {
            ManualStation block = (ManualStation) event.getWorld().getBlockState(event.getPos()).getBlock();
            allow = block.name().equals("pottery_wheel")
                    && (held.isEmpty() ? event.getHand() == net.minecraft.util.EnumHand.MAIN_HAND && HotItems.protects(event.getEntityPlayer().getHeldItemOffhand())
                    : event.getFace() == net.minecraft.util.EnumFacing.UP
                    && ((ManualStationEntity) tile).slots.input.isEmpty()
                    && ((ManualStationEntity) tile).slots.offered("pottery_wheel", held) != null);
        }
        if (allow) event.setUseBlock(net.minecraftforge.fml.common.eventhandler.Event.Result.ALLOW);
    }
}
