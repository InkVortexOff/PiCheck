package pi6.f1xal.ru.check;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public class ActiveCheck {

    public final UUID targetUuid;
    public final String targetName;
    public final String checkKey;
    public final UUID staffUuid;
    public final String staffName;
    public final CompletableFuture<Integer> dbFuture;
    public final String brand;
    public final int ping;
    public final String ip;

    public int secondsLeft;
    public int taskId = -1;

    public ActiveCheck(
            UUID targetUuid,
            String targetName,
            String checkKey,
            UUID staffUuid,
            String staffName,
            CompletableFuture<Integer> dbFuture,
            String brand,
            int ping,
            String ip
    ) {
        this.targetUuid = targetUuid;
        this.targetName = targetName;
        this.checkKey = checkKey;
        this.staffUuid = staffUuid;
        this.staffName = staffName;
        this.dbFuture = dbFuture;
        this.brand = brand;
        this.ping = ping;
        this.ip = ip;
    }
}