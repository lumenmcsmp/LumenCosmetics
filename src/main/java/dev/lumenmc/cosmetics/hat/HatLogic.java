package dev.lumenmc.cosmetics.hat;

/** Pure decision table for /hat so it can be unit tested without a running game. */
public final class HatLogic {
    private HatLogic() {
    }

    public enum Action {
        /** Hand and head both empty. */
        NOTHING_TO_WEAR,
        /** Head item has Curse of Binding and the player cannot bypass it. */
        BOUND,
        /** Item type is blocked by config. */
        BLOCKED,
        /** One item from hand goes on the head; old hat (if any) goes back to inventory/ground. */
        WEAR,
        /** Hand is empty but there is a hat: take it off into the hand/inventory. */
        TAKE_OFF
    }

    public static Action decide(boolean handEmpty, boolean headEmpty, boolean headBound, boolean canBypassBinding,
                                boolean handBlocked) {
        if (!headEmpty && headBound && !canBypassBinding) return Action.BOUND;
        if (handEmpty) return headEmpty ? Action.NOTHING_TO_WEAR : Action.TAKE_OFF;
        if (handBlocked) return Action.BLOCKED;
        return Action.WEAR;
    }
}
