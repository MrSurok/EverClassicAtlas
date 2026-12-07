package ru.everclassic.atlas;

/** Release capabilities are independent of presentation profiles. */
final class ReleaseUiPolicy {
    static final int WORLD_SCREEN=7;
    static final boolean PLANNING_ENABLED=false;
    static final boolean ROUTE_CALCULATION_ENABLED=false;
    static boolean isAvailable(int screen){return screen>=2&&screen<=20&&(screen!=14||PLANNING_ENABLED);}
    static int normalizeScreen(int screen){return screen==14&&!PLANNING_ENABLED?13:isAvailable(screen)?screen:WORLD_SCREEN;}
    private ReleaseUiPolicy(){}
}
