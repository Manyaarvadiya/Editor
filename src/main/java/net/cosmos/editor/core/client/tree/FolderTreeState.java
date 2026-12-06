package net.cosmos.editor.core.client.tree;

import imgui.type.ImString;
import net.cosmos.editor.core.workspace.UniverseWorkspace;
import net.distant.cosmos.api.universe.data.Body;
import net.distant.cosmos.api.universe.data.StarScape;
import net.distant.cosmos.api.universe.data.object.BlackHole;
import net.distant.cosmos.api.universe.data.object.Planet;
import net.distant.cosmos.api.universe.data.object.Star;
import java.util.*;
import net.cosmos.editor.core.client.tree.FolderTreeModel.FolderNode;
import net.cosmos.editor.core.client.shell.CosmosToolbar;
import static net.cosmos.editor.core.client.tree.TreeWidgets.*;
import java.util.function.BiConsumer;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import java.util.function.Predicate;

abstract class FolderTreeState {
    protected FolderTreeState(UniverseWorkspace workspace) {
        this.workspace = workspace;
    }


    protected UniverseWorkspace workspace;

    protected final Map<String, Boolean> expandedStarScape = new HashMap<>();
    protected final Map<String, Boolean> expandedFolder = new HashMap<>();

    protected Map<String, Set<String>> virtualFolders = new HashMap<>();
    protected Map<String, BuiltTree> built = new HashMap<>();

    protected record BuiltTree(int revision, StarScape scape, int folders, FolderNode root){}

    protected enum ClipboardMode { NONE, COPY, CUT }
    protected ClipboardMode clipboardMode = ClipboardMode.NONE;

    protected List<Object> clipboardItems = new ArrayList<>();
    protected List<String> clipboardSourceKeys=new ArrayList<>();
    protected List<StarScape> clipboardSourceStarScapes=new ArrayList<>();

    // one RowFlash for evry row kind, the asset tree shares the same one
    protected final RowFlash rowFlash = new RowFlash();

    protected final Set<String> selectedKeys = new LinkedHashSet<>();
    protected int prunedAt = -1;
    protected String selectionAnchorKey = null;

    protected final List<String> visibleRowOrder = new ArrayList<>();

    protected interface HoveredRowHandle {
        void copy();
        boolean canCut();
        void cut();
        boolean canDelete();
        void delete();
        String flashKey();
        String highlightKey();
    }
    protected HoveredRowHandle hoveredRow;
    protected StarScape hoveredRowStarScape;
    protected String hoveredRowPasteTargetPath;

    protected boolean hoveredEmptySpace = false;

    protected boolean rightClickConsumedThisFrame = false;

    protected String renameTargetKey = null;
    protected ImString renameBuffer = new ImString(64);

    protected final CosmosToolbar toolbar=new CosmosToolbar();

    protected final SearchBar search = new SearchBar("##cosmosTreeSearch", false);

    protected Consumer<StarScape> onEditStarScape;

    protected BiPredicate<Body, StarScape> objectPickEligible;
    protected Consumer<Body> objectPickHandler;
    protected Predicate<StarScape> systemPickEligible;
    protected Consumer<StarScape> systemPickHandler;
    protected String chainNameFor = null;

    protected BiConsumer<Star, StarScape> onEditStar;

    protected BiConsumer<BlackHole, StarScape> onEditBlackhole;

    protected BiConsumer<Planet, StarScape> onEditPlanet;
}
