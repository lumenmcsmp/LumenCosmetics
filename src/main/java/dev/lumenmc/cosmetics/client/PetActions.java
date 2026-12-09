package dev.lumenmc.cosmetics.client;

import dev.lumenmc.cosmetics.net.PetChoosePayload;
import dev.lumenmc.cosmetics.net.PetSelectPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

/** Client to server pet requests; the server validates and answers with a fresh catalog. */
public final class PetActions {
    private PetActions() {
    }

    /** v2 server: sends name and variant. Older server: falls back to the v1 packet (name only). */
    public static void summon(String skin, String name, String variant) {
        if (ClientPlayNetworking.canSend(PetChoosePayload.TYPE)) {
            ClientPlayNetworking.send(new PetChoosePayload(PetChoosePayload.PROTOCOL, PetChoosePayload.Action.SUMMON, skin,
                    name == null ? "" : name, variant == null ? "" : variant));
        } else {
            summon(skin, name);
        }
    }

    public static void summon(String skin, String name) {
        send(new PetSelectPayload(PetSelectPayload.PROTOCOL, PetSelectPayload.Action.SUMMON, skin, name == null ? "" : name));
    }

    public static void dismiss() {
        if (ClientPlayNetworking.canSend(PetChoosePayload.TYPE)) {
            ClientPlayNetworking.send(new PetChoosePayload(PetChoosePayload.PROTOCOL, PetChoosePayload.Action.DISMISS, "", "", ""));
            return;
        }
        send(new PetSelectPayload(PetSelectPayload.PROTOCOL, PetSelectPayload.Action.DISMISS, "", ""));
    }

    private static void send(PetSelectPayload p) {
        if (ClientPlayNetworking.canSend(PetSelectPayload.TYPE)) ClientPlayNetworking.send(p);
    }
}
