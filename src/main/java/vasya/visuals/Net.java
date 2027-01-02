package vasya.visuals;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Пересылка косметики между игроками. Работает там, где мод стоит и на стороне
 * сервера: мир, открытый по сети, или Fabric-сервер с этим модом.
 */
public final class Net implements ModInitializer {
    static final int MAX = 1200;

    public record Looks(UUID player, String data) implements CustomPacketPayload {
        public static final Type<Looks> TYPE = new Type<>(Identifier.fromNamespaceAndPath("vasyavisuals", "looks"));
        public static final StreamCodec<FriendlyByteBuf, Looks> CODEC = StreamCodec.ofMember(Looks::write, Looks::read);

        private static Looks read(FriendlyByteBuf buf) {
            return new Looks(buf.readUUID(), buf.readUtf(MAX));
        }

        private void write(FriendlyByteBuf buf) {
            buf.writeUUID(player);
            buf.writeUtf(data, MAX);
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    private static final Map<UUID, String> LOOKS = new HashMap<>();

    @Override
    public void onInitialize() {
        PayloadTypeRegistry.serverboundPlay().register(Looks.TYPE, Looks.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Looks.TYPE, Looks.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(Looks.TYPE, (payload, context) -> {
            // кто прислал, решает сервер, а не содержимое пакета
            UUID id = context.player().getUUID();
            LOOKS.put(id, payload.data());
            for (var other : PlayerLookup.all(context.server())) {
                if (!other.getUUID().equals(id) && ServerPlayNetworking.canSend(other, Looks.TYPE)) {
                    ServerPlayNetworking.send(other, new Looks(id, payload.data()));
                }
            }
        });
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            if (!ServerPlayNetworking.canSend(handler, Looks.TYPE)) return;
            LOOKS.forEach((id, data) -> ServerPlayNetworking.send(handler.player, new Looks(id, data)));
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> LOOKS.remove(handler.player.getUUID()));
    }
}
