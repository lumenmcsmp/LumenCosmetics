package dev.lumenmc.cosmetics.client;

import dev.lumenmc.cosmetics.net.PetSelectPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

/** Client to server pet requests; the server validates and answers with a fresh catalog. */
public final class PetActions {
    private PetActions() {
    }

    public static void summon(String skin, String name) {
        send(new PetSelectPayload(PetSelectPayload.PROTOCOL, PetSelectPayload.Action.SUMMON, skin, name == null ? "" : name));
    }

    public static void dismiss() {
        send(new PetSelectPayload(PetSelectPayload.PROTOCOL, PetSelectPayload.Action.DISMISS, "", ""));
    }

    private static void send(PetSelectPayload p) {
        if (ClientPlayNetworking.canSend(PetSelectPayload.TYPE)) ClientPlayNetworking.send(p);
    }
}
