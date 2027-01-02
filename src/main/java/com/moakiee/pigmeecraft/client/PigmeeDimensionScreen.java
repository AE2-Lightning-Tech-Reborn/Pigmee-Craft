package com.moakiee.pigmeecraft.client;

import com.moakiee.pigmeecraft.client.gui.PigmeeButton;
import com.moakiee.pigmeecraft.client.gui.PigmeeUi;
import com.moakiee.pigmeecraft.dimension.PigmeeDimensionAccess;
import com.moakiee.pigmeecraft.dimension.PigmeeDimensionData.Entry;
import com.moakiee.pigmeecraft.dimension.PigmeeDimensionKind;
import com.moakiee.pigmeecraft.dimension.PigmeeDimensionLayout;
import com.moakiee.pigmeecraft.dimension.PigmeeDimensionLayout.Cell;
import com.moakiee.pigmeecraft.dimension.PigmeeDimensionMaterials;
import com.moakiee.pigmeecraft.dimension.PigmeeDimensionPattern;
import com.moakiee.pigmeecraft.menu.PigmeeDimensionMenu;
import com.moakiee.pigmeecraft.network.PigmeeDimensionActionPacket;
import com.moakiee.pigmeecraft.registry.PigmeeBlocks;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.network.PacketDistributor;

/** Frequency-style local pages. Only a confirmed action changes the server's entrance or dimension. */
public final class PigmeeDimensionScreen extends AbstractContainerScreen<PigmeeDimensionMenu> {
    private enum Page { LIST, CREATE, SETTINGS, MEMBERS }
    private int panelWidth = 288, panelHeight = 236;
    private static final int ROWS = 5, MEMBER_ROWS = 3, FOOTER = 207;
    private static final int SELECTED = 0xff984867, PAPER = 0xfff1dfe5, HOVER = 0xffffedf2;
    private static final int DISABLED_TEXT = 0xff7f6370, BADGE_BG = 0xffe6ccd5;
    private static final DyeColor[] COLORS = {
            DyeColor.WHITE, DyeColor.LIGHT_GRAY, DyeColor.GRAY, DyeColor.BLACK,
            DyeColor.BROWN, DyeColor.RED, DyeColor.ORANGE, DyeColor.YELLOW,
            DyeColor.LIME, DyeColor.GREEN, DyeColor.CYAN, DyeColor.LIGHT_BLUE,
            DyeColor.BLUE, DyeColor.PURPLE, DyeColor.MAGENTA, DyeColor.PINK
    };

    private final List<Entry> entries;
    private final List<Block> materials = PigmeeDimensionMaterials.all();
    private final PigmeeMaterialPreview preview = new PigmeeMaterialPreview();
    private final List<MaterialButton> cells = new ArrayList<>();
    private final List<Runnable> partTooltipUpdaters = new ArrayList<>();
    private final Form creation = new Form(null);
    private Form settings;
    private Entry selected;
    private List<PigmeeDimensionAccess.MemberView> members = List.of();
    private Page page;
    private int listPage, memberPage;
    private String target = "";
    private byte role;
    private boolean editing, painting;
    private byte[] draft;
    private int brush, lastPainted = -1;

    private final class Form {
        String name;
        PigmeeDimensionKind kind;
        boolean shared;
        int frame, center, fill;
        Cell part = Cell.FRAME;
        byte[] pattern;
        boolean painted;

        Form(Entry entry) {
            name = entry == null ? text("default_name").getString() : entry.access().getName();
            kind = entry == null ? PigmeeDimensionKind.ODD : entry.kind();
            shared = entry != null && entry.access().getSecurity() == PigmeeDimensionAccess.SecurityLevel.PUBLIC;
            frame = materials.indexOf((entry == null ? PigmeeDimensionMaterials.defaultFrame() : entry.palette().frame()).getBlock());
            center = materials.indexOf((entry == null ? PigmeeDimensionMaterials.defaultCenter() : entry.palette().center()).getBlock());
            fill = materials.indexOf((entry == null ? PigmeeDimensionMaterials.floor() : entry.palette().fill()).getBlock());
            if (kind == PigmeeDimensionKind.CUSTOM) pattern = PigmeeDimensionPattern.encode(entry.palette().cells());
        }

        int material(Cell cell) {
            return switch (cell) {
                case FRAME -> frame;
                case CENTER -> center;
                case FLOOR -> fill;
            };
        }

        void choose(int index) {
            switch (part) {
                case FRAME -> frame = index;
                case CENTER -> center = index;
                case FLOOR -> fill = index;
            }
        }

        byte[] template(boolean even) {
            return PigmeeDimensionPattern.encode(PigmeeDimensionPattern.template(even,
                    materials.get(frame).defaultBlockState(), materials.get(center).defaultBlockState(),
                    materials.get(fill).defaultBlockState()));
        }
    }

    public PigmeeDimensionScreen(PigmeeDimensionMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 288, 236);
        entries = menu.entries();
        if (!entries.isEmpty()) {
            select(entries.stream().filter(e -> e.id() == menu.selected()).findFirst().orElse(entries.getFirst()));
        }
        page = entries.isEmpty() && canCreate() ? Page.CREATE : Page.LIST;
        panelWidth = 288;
        panelHeight = 236;
    }

    private static Component text(String key, Object... args) {
        return Component.translatable("gui.pigmeecraft.pigmee_dimension." + key, args);
    }

    private static Component kindLabel(PigmeeDimensionKind kind) {
        return text(kind.name().toLowerCase(Locale.ROOT));
    }

    private Form form() { return page == Page.CREATE ? creation : settings; }
    private boolean canCreate() { return menu.mayBind() && menu.owned() < menu.limit(); }

    private void select(Entry entry) {
        if (selected == entry) return;
        selected = entry;
        settings = new Form(entry);
        listPage = entries.indexOf(entry) / ROWS;
        target = "";
        memberPage = 0;
        role = PigmeeDimensionAccess.MEMBERSHIP_SET_USER;
    }

    @Override
    protected void init() {
        super.init();
        layout();
    }

    private void layout() {
        setFocused((GuiEventListener) null);
        clearWidgets();
        cells.clear();
        partTooltipUpdaters.clear();
        panelWidth = editing ? 318 : 288;
        panelHeight = editing ? 238 : 236;
        leftPos = (width - panelWidth) / 2;
        topPos = (height - panelHeight) / 2;
        if (editing) {
            initEditor();
            return;
        }
        tab(Page.LIST, "list", Items.MAP);
        var create = tab(Page.CREATE, "new", Items.WRITABLE_BOOK);
        create.active = canCreate();
        if (!create.active) create.setTooltip(Tooltip.create(text(menu.mayBind() ? "limit" : "no_bind")));
        if (selected != null && page != Page.CREATE) {
            var access = selected.access().getPlayerAccess(menu.viewer());
            if (access.isOwner()) tab(Page.SETTINGS, "settings", Items.COMPARATOR);
            if (access.isManager()) tab(Page.MEMBERS, "members", Items.PLAYER_HEAD);
        }
        switch (page) {
            case LIST -> buildList();
            case CREATE, SETTINGS -> buildForm();
            case MEMBERS -> buildMembers();
        }
    }

    private Choice tab(Page destination, String key, Item item) {
        ItemStack icon = new ItemStack(item);
        return addRenderableWidget(new Choice(8 + children().size() * 69, 0, 65, 22, text(key),
                () -> page == destination, () -> { page = destination; layout(); }) {
            @Override
            protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
                boolean picked = page == destination, hot = active && isHoveredOrFocused();
                int x = getX(), y = getY(), w = width, h = height;
                if (picked) {
                    // Seamless folder tab fused into the window header below (y+22..y+24).
                    g.fill(x, y, x + w, y + h + 1, PigmeeUi.BORDER);
                    g.fill(x + 1, y + 1, x + w - 1, y + h + 2, PigmeeUi.LIGHT);
                    g.fill(x + 2, y + 2, x + w - 1, y + h + 2, PigmeeUi.HEADER);
                    g.item(icon, x + 4, y + 4);
                    centered(g, getMessage(), x + 21, y + 8, 42, 0xffffffff);
                } else {
                    int ty = y + 2, th = h - 2;
                    g.fill(x, ty, x + w, ty + th, PigmeeUi.BORDER);
                    g.fill(x + 1, ty + 1, x + w - 1, ty + th, PigmeeUi.LIGHT);
                    g.fill(x + 2, ty + 2, x + w - 1, ty + th, hot ? HOVER : active ? PAPER : PigmeeUi.PANEL);
                    g.fill(x + 1, ty + th - 1, x + w - 1, ty + th, PigmeeUi.SLOT_TOP);
                    if (hot) g.fill(x + 1, ty + 1, x + w - 1, ty + 2, PigmeeUi.HEADER);
                    g.item(icon, x + 4, ty + 2);
                    centered(g, getMessage(), x + 21, ty + 6, 42, active ? PigmeeUi.TEXT : DISABLED_TEXT);
                }
            }
        });
    }

    private PigmeeButton button(int x, int y, int w, Component label, Runnable action) {
        return addRenderableWidget(new PigmeeButton(leftPos + x, topPos + y, w, 20, label, b -> action.run()));
    }

    private void pager(int y, int index, int count, int size, IntConsumer change) {
        if (count <= size) return;
        button(10, y, 22, Component.literal("<"), () -> { change.accept(index - 1); layout(); }).active = index > 0;
        button(82, y, 22, Component.literal(">"), () -> { change.accept(index + 1); layout(); }).active = (index + 1) * size < count;
    }

    private void buildList() {
        for (int i = 0; i < ROWS && listPage * ROWS + i < entries.size(); i++) {
            var entry = entries.get(listPage * ROWS + i);
            var name = Component.literal("#" + entry.id() + "  " + entry.access().getName());
            var access = text("access_" + entry.access().getPlayerAccess(menu.viewer()).getId());
            var privacy = text(entry.access().getSecurity() == PigmeeDimensionAccess.SecurityLevel.PUBLIC ? "public" : "private");
            var row = addRenderableWidget(new Choice(10, 61 + i * 27, 268, 25, name,
                    () -> selected == entry, () -> { select(entry); layout(); }) {
                @Override void drawContent(GuiGraphicsExtractor g, int color) {
                    int x = getX(), y = getY() + 9;
                    fitted(g, name, x + 7, y, 129, color);
                    centered(g, kindLabel(entry.kind()), x + 138, y, 45, color);
                    centered(g, access, x + 184, y, 40, color);
                    if (entry.id() == menu.bound()) {
                        boolean picked = selected == entry;
                        int bx = x + 225, by = getY() + 5, bw = 39, bh = 15;
                        g.fill(bx, by, bx + bw, by + bh, picked ? PAPER : PigmeeUi.HEADER);
                        g.fill(bx + 1, by + 1, bx + bw - 1, by + bh - 1, picked ? PAPER : BADGE_BG);
                        centered(g, text("bound"), bx + 1, by + 4, bw - 2, picked ? SELECTED : PigmeeUi.ACCENT_TEXT);
                    }
                }
            });
            row.setTooltip(Tooltip.create(name.copy().append("\n").append(privacy)));
        }
        pager(FOOTER, listPage, entries.size(), ROWS, value -> select(entries.get(value * ROWS)));
        if (selected == null) return;
        if (menu.mayBind() && selected.id() != menu.bound()) {
            button(128, FOOTER, 72, text("bind"), () -> send(PigmeeDimensionActionPacket.BIND));
        }
        button(206, FOOTER, 72, text("enter"), () -> send(PigmeeDimensionActionPacket.ENTER)).setHighlighted(true);
    }

    private void buildForm() {
        Form form = form();
        var name = addRenderableWidget(PigmeeUi.styledEditBox(font, leftPos + 48, topPos + 48, 132,
                PigmeeDimensionAccess.MAX_NAME_LENGTH, text("name")));
        name.setValue(form.name);
        for (int i = 0; i < 2; i++) {
            boolean shared = i == 1;
            var choice = addRenderableWidget(new Choice(188 + i * 46, 47, 44, 20,
                    text(shared ? "public_short" : "private_short"),
                    () -> form.shared == shared, () -> form.shared = shared));
            choice.setTooltip(Tooltip.create(text(shared ? "public" : "private")));
        }
        if (page == Page.CREATE) {
            for (var kind : PigmeeDimensionKind.values()) {
                var choice = addRenderableWidget(new Choice(48 + kind.ordinal() * 77, 72, 76, 18, kindLabel(kind),
                        () -> form.kind == kind, () -> {
                            if (form.kind == kind) return;
                            if (kind == PigmeeDimensionKind.CUSTOM && !form.painted) {
                                form.pattern = form.template(form.kind == PigmeeDimensionKind.EVEN);
                            }
                            form.kind = kind;
                            layout();
                        }));
                choice.setTooltip(Tooltip.create(sizeLabel(kind)));
            }
        }
        if (form.kind == PigmeeDimensionKind.CUSTOM) {
            button(10, 175, 160, text("edit_pattern"), () -> {
                draft = form.pattern.clone();
                brush = form.frame;
                editing = true;
                layout();
            });
        } else {
            partButton(Cell.FRAME, "frame", 97);
            partButton(Cell.CENTER, "center", 120);
            partButton(Cell.FLOOR, "floor", 143);
            palette();
        }
        boolean creating = page == Page.CREATE;
        var save = button(192, FOOTER, 86, text(creating ? "create" : "save"),
                () -> send(creating ? PigmeeDimensionActionPacket.CREATE : PigmeeDimensionActionPacket.CONFIGURE));
        save.setHighlighted(true);
        save.active = !form.name.isBlank();
        name.setResponder(value -> { form.name = value; save.active = !value.isBlank(); });
    }

    private void partButton(Cell part, String key, int y) {
        Form form = form();
        var choice = addRenderableWidget(new Choice(10, y, 196, 20, text(key), () -> form.part == part, () -> form.part = part) {
            @Override void drawContent(GuiGraphicsExtractor g, int color) {
                var block = materials.get(form.material(part));
                g.text(font, getMessage(), getX() + 6, getY() + 6, color, false);
                preview.draw(g, block, getX() + 42, getY() + 3, 14);
                fitted(g, block.getName(), getX() + 60, getY() + 6, 132, color);
            }
        });
        Runnable syncTip = () -> choice.setTooltip(Tooltip.create(materials.get(form.material(part)).getName()));
        syncTip.run();
        partTooltipUpdaters.add(syncTip);
    }

    private void palette() {
        // The screen groups plain/framed colors by hue. Wire and save indices retain their original order.
        for (int i = 0; i < COLORS.length; i++) {
            for (int row = 0; row < 2; row++) {
                var panels = row == 0 ? PigmeeBlocks.PIGMEE_BUILDING_PANELS : PigmeeBlocks.PIGMEE_FRAMED_BUILDING_PANELS;
                int index = materials.indexOf(panels.get(COLORS[i]).get());
                int x = editing ? 178 + i % 8 * 16 : 50 + i * 13;
                int y = editing ? 85 + row * 58 + i / 8 * 16 : 170 + row * 15;
                addRenderableWidget(new MaterialButton(leftPos + x, topPos + y, editing ? 16 : 13, index, true));
            }
        }
        addRenderableWidget(new MaterialButton(leftPos + (editing ? 178 : 261), topPos + (editing ? 182 : 175),
                editing ? 18 : 17, materials.indexOf(PigmeeBlocks.PIGMEE_BUILDING_BLOCK.get()), true));
    }

    private void buildMembers() {
        members = selected.access().members();
        var member = addRenderableWidget(PigmeeUi.styledEditBox(font, leftPos + 10, topPos + 154, 268, 36, text("member")));
        member.setHint(text("member").copy().withColor(0xffb79aa8));
        member.setValue(target);
        for (int i = 0; i < MEMBER_ROWS && memberPage * MEMBER_ROWS + i < members.size(); i++) {
            var entry = members.get(memberPage * MEMBER_ROWS + i);
            String uuid = entry.uuid().toString();
            var row = addRenderableWidget(new Choice(10, 67 + i * 22, 268, 20, Component.literal(entry.name()),
                    () -> target.equals(uuid), () -> member.setValue(uuid)) {
                @Override void drawContent(GuiGraphicsExtractor g, int color) {
                    fitted(g, getMessage(), getX() + 6, getY() + 6, 184, color);
                    centered(g, text("access_" + entry.level().getId()), getX() + 195, getY() + 6, 68, color);
                }
            });
            row.setTooltip(Tooltip.create(Component.literal(uuid)));
        }
        boolean owner = selected.access().getPlayerAccess(menu.viewer()).isOwner();
        int step = owner ? 67 : 135;
        for (byte i = 0; i < 4; i++) {
            if (!owner && i != PigmeeDimensionAccess.MEMBERSHIP_SET_USER && i != PigmeeDimensionAccess.MEMBERSHIP_CANCEL) continue;
            byte operation = i;
            int slot = owner ? i : i / 2;
            int bx = 10 + slot * step;
            int bw = owner ? (i == 3 ? 67 : 66) : 133;
            var choice = addRenderableWidget(new Choice(bx, 178, bw, 19,
                    text("role_" + i), () -> role == operation, () -> role = operation));
            choice.setTooltip(Tooltip.create(choice.getMessage()));
        }
        pager(FOOTER, memberPage, members.size(), MEMBER_ROWS, value -> memberPage = value);
        var apply = button(178, FOOTER, 100, text("apply_member"), () -> send(PigmeeDimensionActionPacket.MEMBER));
        apply.setHighlighted(true);
        apply.active = !target.isBlank();
        member.setResponder(value -> { target = value; apply.active = !value.isBlank(); });
    }

    @Override protected boolean hasClickedOutside(double mx, double my, int xo, int yo) {
        return mx < xo || my < yo || mx >= xo + panelWidth || my >= yo + panelHeight;
    }
    public int getXSize() { return panelWidth; }
    public int getYSize() { return panelHeight; }

    private void send(int action) {
        Form form = form();
        net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new PigmeeDimensionActionPacket(menu.containerId, action,
                page == Page.CREATE ? 0 : selected.id(), form.name, form.kind, form.frame, form.center, form.fill,
                form.shared, target.strip(), role, form.kind == PigmeeDimensionKind.CUSTOM ? form.pattern : new byte[0]));
    }

    private static Component sizeLabel(PigmeeDimensionKind kind) {
        return text(kind.name().toLowerCase(Locale.ROOT) + "_size");
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        int x = leftPos, y = topPos;
        if (editing) {
            PigmeeUi.drawWindow(g, x, y, panelWidth, panelHeight);
            PigmeeUi.drawWell(g, x + 8, y + 42, 160, 160, PigmeeUi.SLOT);
            // Current brush material swatch next to brush name.
            g.fill(x + 178, y + 42, x + 194, y + 58, PigmeeUi.TEXT);
            g.fill(x + 179, y + 43, x + 193, y + 57, 0xffffffff);
            preview.draw(g, materials.get(brush), x + 180, y + 44, 12);
            return;
        }
        PigmeeUi.drawWindow(g, x, y + 22, panelWidth, panelHeight - 22);
        g.fill(x + 9, y + 202, x + 279, y + 203, PigmeeUi.SLOT_TOP);
        g.fill(x + 9, y + 203, x + 279, y + 204, PigmeeUi.LIGHT);
        if (page == Page.LIST) {
            PigmeeUi.drawWell(g, x + 9, y + 60, 270, 135, PigmeeUi.SLOT);
        } else if (page == Page.MEMBERS) {
            PigmeeUi.drawWell(g, x + 9, y + 66, 270, 66, PigmeeUi.SLOT);
            PigmeeUi.drawWell(g, x + 10, y + 154, 268, 18, PigmeeUi.WELL);
        } else {
            PigmeeUi.drawWell(g, x + 48, y + 48, 132, 18, PigmeeUi.WELL);
            Form form = form();
            boolean custom = form.kind == PigmeeDimensionKind.CUSTOM;
            if (custom) {
                PigmeeUi.drawWell(g, x + 10, y + 98, 160, 69, PAPER);
            }
            int size = custom ? 6 : 4;
            int px = x + 276 - size * 16, py = y + 98;
            PigmeeUi.drawWell(g, px, py, size * 16, size * 16, PigmeeUi.WELL);
            for (int z = 0; z < 16; z++) for (int col = 0; col < 16; col++) {
                int index = custom ? Byte.toUnsignedInt(form.pattern[z * 16 + col])
                        : form.material(PigmeeDimensionLayout.cell(form.kind == PigmeeDimensionKind.EVEN, col, z));
                preview.draw(g, materials.get(index), px + col * size, py + z * size, size);
            }
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        if (editing) {
            g.text(font, text("editor_title"), 8, 6, 0xffffffff, false);
            g.text(font, text("paint_help"), 8, 24, PigmeeUi.MUTED, false);
            wrap(g, materials.get(brush).getName(), 199, 42, 111, PigmeeUi.TEXT);
            g.text(font, text("plain"), 178, 72, PigmeeUi.MUTED, false);
            g.text(font, text("framed"), 178, 130, PigmeeUi.MUTED, false);
            fitted(g, PigmeeBlocks.PIGMEE_BUILDING_BLOCK.get().getName(), 201, 187, 110, PigmeeUi.MUTED);
            return;
        }
        var quota = text("quota", menu.owned(), menu.limit());
        int quotaX = 278 - font.width(quota);
        fitted(g, title, 10, 28, quotaX - 15, 0xffffffff);
        g.text(font, quota, quotaX, 28, 0xffffffff, false);
        if (page == Page.LIST) {
            g.text(font, text("name"), 17, 48, PigmeeUi.MUTED, false);
            centered(g, text("template"), 148, 48, 45, PigmeeUi.MUTED);
            centered(g, text("role"), 194, 48, 40, PigmeeUi.MUTED);
            if (entries.isEmpty()) {
                centered(g, text("empty"), 10, 119, 268, PigmeeUi.TEXT);
                if (!canCreate()) centered(g, text(menu.mayBind() ? "limit" : "no_bind"), 10, 213, 268, PigmeeUi.MUTED);
            }
            pageLabel(g, listPage, entries.size(), ROWS);
        } else if (page == Page.MEMBERS) {
            var count = text("members").copy().append(": " + members.size());
            int countX = 278 - font.width(count);
            fitted(g, Component.literal("#" + selected.id() + "  " + selected.access().getName()), 10, 50, countX - 18, PigmeeUi.TEXT);
            g.text(font, count, countX, 50, PigmeeUi.MUTED, false);
            g.text(font, text("member"), 10, 140, PigmeeUi.TEXT, false);
            pageLabel(g, memberPage, members.size(), MEMBER_ROWS);
        } else {
            Form form = form();
            g.text(font, text("name"), 10, 53, PigmeeUi.TEXT, false);
            g.text(font, text("template"), 10, 77, PigmeeUi.TEXT, false);
            if (page == Page.SETTINGS) {
                var kindText = kindLabel(form.kind);
                int badgeW = font.width(kindText) + 12;
                g.fill(48, 74, 48 + badgeW, 88, PigmeeUi.SLOT_TOP);
                g.fill(49, 75, 47 + badgeW, 87, PAPER);
                g.text(font, kindText, 54, 77, PigmeeUi.ACCENT_TEXT, false);
                int sizeX = 48 + badgeW + 8;
                fitted(g, sizeLabel(form.kind), sizeX, 77, 278 - sizeX, PigmeeUi.MUTED);
            }
            if (form.kind == PigmeeDimensionKind.CUSTOM) {
                int nextY = wrap(g, text("custom_help"), 16, 104, 148, PigmeeUi.TEXT);
                wrap(g, text("paint_help"), 16, nextY + 5, 148, PigmeeUi.MUTED);
            } else {
                g.text(font, text("plain"), 10, 172, PigmeeUi.MUTED, false);
                g.text(font, text("framed"), 10, 187, PigmeeUi.MUTED, false);
            }
            fitted(g, page == Page.CREATE ? sizeLabel(form.kind) : text("new_chunks"), 10, 213, 177, PigmeeUi.MUTED);
        }
    }

    private void pageLabel(GuiGraphicsExtractor g, int index, int count, int size) {
        if (count > size) centered(g, Component.literal((index + 1) + " / " + Math.ceilDiv(count, size)),
                33, FOOTER + 6, 48, PigmeeUi.TEXT);
    }

    private void fitted(GuiGraphicsExtractor g, Component message, int x, int y, int width, int color) {
        String label = message.getString();
        if (font.width(label) > width) label = font.plainSubstrByWidth(label, width - font.width("…")) + "…";
        g.text(font, label, x, y, color, false);
    }

    private int wrap(GuiGraphicsExtractor g, Component message, int x, int y, int width, int color) {
        int curY = y;
        for (var line : font.split(message, width)) {
            g.text(font, line, x, curY, color, false);
            curY += 11;
        }
        return curY;
    }

    private void centered(GuiGraphicsExtractor g, Component message, int x, int y, int width, int color) {
        fitted(g, message, x + Math.max(0, (width - font.width(message)) / 2), y, width, color);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        extractTooltip(graphics, mouseX, mouseY);
    }

    private class Choice extends AbstractButton {
        private final BooleanSupplier chosen;
        private final Runnable action;

        Choice(int x, int y, int w, int h, Component label, BooleanSupplier chosen, Runnable action) {
            super(leftPos + x, topPos + y, w, h, label);
            this.chosen = chosen;
            this.action = action;
        }

        @Override public void onPress(net.minecraft.client.input.InputWithModifiers input) { action.run(); }

        @Override
        protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
            boolean picked = chosen.getAsBoolean(), hot = active && isHoveredOrFocused();
            int x = getX(), y = getY();
            g.fill(x, y, x + width, y + height, picked ? SELECTED : hot ? HOVER : active ? PAPER : PigmeeUi.PANEL);
            g.fill(x, y + height - 1, x + width, y + height, picked ? PigmeeUi.WELL : PigmeeUi.SLOT_TOP);
            if (hot) g.outline(x, y, width, height, PigmeeUi.ACCENT_TEXT);
            drawContent(g, picked ? 0xffffffff : active ? PigmeeUi.TEXT : PigmeeUi.SHADOW);
        }

        void drawContent(GuiGraphicsExtractor g, int color) {
            centered(g, getMessage(), getX(), getY() + (height - 8) / 2, width, color);
        }

        @Override protected void updateWidgetNarration(NarrationElementOutput output) { defaultButtonNarrationText(output); }
    }

    private void initEditor() {
        for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            cells.add(addRenderableWidget(new MaterialButton(leftPos + 8 + x * 10, topPos + 42 + z * 10, 10, z * 16 + x, false)));
        }
        palette();
        button(8, 210, 74, text("odd_template"), () -> useTemplate(false));
        button(86, 210, 74, text("even_template"), () -> useTemplate(true));
        button(164, 210, 50, text("fill"), () -> { Arrays.fill(draft, (byte) brush); updateCells(); });
        button(218, 210, 44, text("done"), () -> closeEditor(true)).setHighlighted(true);
        button(266, 210, 44, text("cancel"), () -> closeEditor(false));
    }

    private void useTemplate(boolean even) {
        draft = form().template(even);
        updateCells();
    }

    private void closeEditor(boolean apply) {
        if (apply) {
            form().pattern = draft;
            form().painted = true;
        }
        editing = painting = false;
        lastPainted = -1;
        layout();
    }

    private void updateCells() { cells.forEach(MaterialButton::updateLabel); }

    private int cellAt(double mouseX, double mouseY) {
        double x = mouseX - leftPos - 8, z = mouseY - topPos - 42;
        return x < 0 || z < 0 || x >= 160 || z >= 160 ? -1 : (int) z / 10 * 16 + (int) x / 10;
    }

    private void paint(int cell) {
        draft[cell] = (byte) brush;
        cells.get(cell).updateLabel();
    }

    @Override
    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        double x = event.x(), y = event.y(); int button = event.button();
        int cell = editing ? cellAt(x, y) : -1;
        if (cell >= 0 && (button == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT || button == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT)) {
            if (button == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT) brush = Byte.toUnsignedInt(draft[cell]);
            else {
                paint(cell);
                painting = true;
                lastPainted = cell;
                setFocused(cells.get(cell));
            }
            return true;
        }
        boolean handled = super.mouseClicked(event, doubleClick);
        // A page action can remove its own button while the parent is still dispatching the click.
        if (getFocused() != null && !children().contains(getFocused())) setFocused((GuiEventListener) null);
        return handled;
    }

    @Override
    public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double dx, double dy) {
        double x = event.x(), y = event.y(); int button = event.button();
        if (editing && painting && button == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT) {
            int cell = cellAt(x, y);
            if (cell >= 0) {
                int from = lastPainted < 0 ? cell : lastPainted;
                int x0 = from % 16, z0 = from / 16, x1 = cell % 16, z1 = cell / 16;
                int steps = Math.max(Math.abs(x1 - x0), Math.abs(z1 - z0));
                for (int i = 0; i <= steps; i++) {
                    float t = steps == 0 ? 0 : (float) i / steps;
                    paint(Math.round(z0 + (z1 - z0) * t) * 16 + Math.round(x0 + (x1 - x0) * t));
                }
            }
            lastPainted = cell;
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
        double x = event.x(), y = event.y(); int button = event.button();
        if (editing && painting && button == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT) { painting = false; lastPainted = -1; return true; }
        return super.mouseReleased(event);
    }

    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        int key = event.key();
        if (editing && event.isEscape()) { closeEditor(false); return true; }
        if (getFocused() instanceof EditBox box && box.isFocused() && minecraft.options.keyInventory.matches(event)) {
            box.keyPressed(event);
            return true;
        }
        return super.keyPressed(event);
    }

    private final class MaterialButton extends AbstractButton {
        private final int index;
        private final boolean selector;

        private MaterialButton(int x, int y, int size, int index, boolean selector) {
            super(x, y, size, size, Component.empty());
            this.index = index;
            this.selector = selector;
            updateLabel();
        }

        private int material() { return selector ? index : Byte.toUnsignedInt(draft[index]); }

        private void updateLabel() {
            var label = materials.get(material()).getName();
            if (!selector) label = Component.literal("(" + index % 16 + ", " + index / 16 + ") ").append(label);
            setMessage(label);
            setTooltip(Tooltip.create(label));
        }

        @Override public void onPress(net.minecraft.client.input.InputWithModifiers input) {
            if (!selector) paint(index);
            else if (editing) brush = index;
            else {
                form().choose(index);
                partTooltipUpdaters.forEach(Runnable::run);
            }
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            boolean picked = selector && (editing ? brush : form().material(form().part)) == index;
            int x = getX(), y = getY();
            int rim = picked ? PigmeeUi.TEXT : isHoveredOrFocused()
                    ? (selector ? PigmeeUi.LIGHT : PigmeeUi.ACCENT_TEXT) : PigmeeUi.SHADOW;
            graphics.fill(x, y, x + width, y + height, rim);
            int inset = 1;
            if (picked) {
                graphics.fill(x + 1, y + 1, x + width - 1, y + height - 1, 0xffffffff);
                inset = 2;
            }
            preview.draw(graphics, materials.get(material()), x + inset, y + inset, width - inset * 2);
        }

        @Override protected void updateWidgetNarration(NarrationElementOutput output) { defaultButtonNarrationText(output); }
    }
}
