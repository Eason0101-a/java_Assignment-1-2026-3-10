import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Scanner;

public class TeachingWerewolfGame {
    private enum Camp {
        GOOD,
        BAD,
        NEUTRAL
    }

    private enum Role {
        WEREWOLF,
        SEER,
        GUARD,
        ASSASSIN,
        VILLAGER
    }

    private static class Player {
        private final int id;
        private final Role role;
        private boolean alive;

        Player(int id, Role role) {
            this.id = id;
            this.role = role;
            this.alive = true;
        }

        int getId() {
            return id;
        }

        Role getRole() {
            return role;
        }

        boolean isAlive() {
            return alive;
        }

        void kill() {
            alive = false;
        }

        String getPublicInfo() {
            return "玩家 " + id + " [" + (alive ? "存活" : "死亡") + "]";
        }
    }

    private static final Random RANDOM = new Random();

    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);

        System.out.println("=== 教學版狼人殺（進階） ===");
        System.out.println("（單機輪流操作模式）");
        int playerCount = readIntInRange(scanner, "請輸入玩家人數（4-10）：", 4, 10);

        Map<Role, Integer> roleConfig = setupRoleConfig(scanner, playerCount);
        List<Player> players = createPlayers(roleConfig, playerCount);
        showRoleAssignment(players, scanner);

        int round = 1;
        while (true) {
            System.out.println();
            System.out.println("========== 第 " + round + " 回合 ==========");

            Integer nightVictim = runNightPhase(players, scanner);
            if (checkWinCondition(players)) {
                break;
            }

            runDayPhase(players, scanner, nightVictim);
            if (checkWinCondition(players)) {
                break;
            }

            round++;
        }

        printFinalRoles(players);
        scanner.close();
    }

    private static Map<Role, Integer> setupRoleConfig(Scanner scanner, int playerCount) {
        System.out.println();
        System.out.println("=== 角色設定 ===");
        System.out.println("請輸入各角色人數，剩餘名額會自動補村民。");

        int remaining = playerCount;
        int werewolfCount = readIntInRange(scanner,
                "狼人數量（至少 1，最多 " + (remaining - 1) + "）：",
                1,
                remaining - 1);
        remaining -= werewolfCount;

        int seerCount = readIntInRange(scanner,
                "預言家數量（0-" + remaining + "）：",
                0,
                remaining);
        remaining -= seerCount;

        int guardCount = readIntInRange(scanner,
                "守衛數量（0-" + remaining + "）：",
                0,
                remaining);
        remaining -= guardCount;

        int assassinCount = readIntInRange(scanner,
                "中立刺客數量（0-" + remaining + "）：",
                0,
                remaining);
        remaining -= assassinCount;

        int villagerCount = remaining;

        Map<Role, Integer> roleConfig = new EnumMap<>(Role.class);
        roleConfig.put(Role.WEREWOLF, werewolfCount);
        roleConfig.put(Role.SEER, seerCount);
        roleConfig.put(Role.GUARD, guardCount);
        roleConfig.put(Role.ASSASSIN, assassinCount);
        roleConfig.put(Role.VILLAGER, villagerCount);

        System.out.println("角色配置完成：狼人 " + werewolfCount
                + "、預言家 " + seerCount
                + "、守衛 " + guardCount
                + "、中立刺客 " + assassinCount
                + "、村民 " + villagerCount + "。\n");
        return roleConfig;
    }

    private static List<Player> createPlayers(Map<Role, Integer> roleConfig, int playerCount) {
        List<Role> roles = new ArrayList<>();
        for (Map.Entry<Role, Integer> entry : roleConfig.entrySet()) {
            for (int i = 0; i < entry.getValue(); i++) {
                roles.add(entry.getKey());
            }
        }

        if (roles.size() != playerCount) {
            throw new IllegalStateException("角色數量與玩家人數不一致");
        }

        Collections.shuffle(roles, RANDOM);

        List<Player> players = new ArrayList<>();
        for (int i = 0; i < playerCount; i++) {
            players.add(new Player(i + 1, roles.get(i)));
        }
        return players;
    }

    private static void showRoleAssignment(List<Player> players, Scanner scanner) {
        System.out.println("現在開始分配角色。");
        System.out.println("請依序將鍵盤交給每位玩家。");

        for (Player player : players) {
            System.out.println();
            System.out.print("玩家 " + player.getId() + "，按 Enter 查看你的角色...");
            scanner.nextLine();

            System.out.println("你的角色是：" + roleName(player.getRole()));
            System.out.println(roleDescription(player.getRole()));
            System.out.print("請記住後按 Enter 繼續。");
            scanner.nextLine();
        }
    }

    private static Integer runNightPhase(List<Player> players, Scanner scanner) {
        System.out.println();
        System.out.println("--- 夜晚階段 ---");

        Integer werewolfTarget = null;
        Integer assassinTarget = null;
        Integer guardTarget = null;

        if (countAliveByRole(players, Role.WEREWOLF) > 0) {
            System.out.println("狼人行動：選擇 1 位存活且非狼人的玩家擊殺。");
            printAlivePlayers(players);
            werewolfTarget = readAliveTarget(scanner, players, "狼人請輸入目標玩家編號：", true, Role.WEREWOLF);
        }

        if (hasAliveRole(players, Role.GUARD)) {
            System.out.println("守衛行動：選擇 1 位存活玩家進行守護。");
            printAlivePlayers(players);
            guardTarget = readAliveTarget(scanner, players, "守衛請輸入守護玩家編號：", false, null);
        }

        if (hasAliveRole(players, Role.SEER)) {
            System.out.println("預言家行動：查驗 1 位存活玩家。");
            printAlivePlayers(players);
            int seerTarget = readAliveTarget(scanner, players, "預言家請輸入查驗玩家編號：", false, null);
            Player targetPlayer = getPlayerById(players, seerTarget);
            System.out.println("查驗結果：玩家 " + seerTarget + " 屬於"
                    + campName(getCamp(targetPlayer.getRole())) + "。");
            System.out.print("按 Enter 繼續...");
            scanner.nextLine();
        }

        int aliveAssassinCount = countAliveByRole(players, Role.ASSASSIN);
        if (aliveAssassinCount > 0) {
            System.out.println("中立刺客行動：場上有 " + aliveAssassinCount + " 位刺客，請共同選擇 1 位其他存活玩家。");
            printAlivePlayers(players);
            assassinTarget = readAliveTarget(scanner,
                    players,
                    "刺客請輸入目標玩家編號（不可選刺客）：",
                    false,
                    Role.ASSASSIN);
        }

        if (werewolfTarget == null && assassinTarget == null) {
            System.out.println("夜晚結果：今晚無人發動攻擊。");
            return null;
        }

        List<Integer> deaths = new ArrayList<>();
        if (werewolfTarget != null) {
            applyNightAttack(players, deaths, werewolfTarget, guardTarget, "狼人");
        }
        if (assassinTarget != null) {
            applyNightAttack(players, deaths, assassinTarget, guardTarget, "中立刺客");
        }

        if (deaths.isEmpty()) {
            System.out.println("夜晚結果：無人死亡。");
            return null;
        }

        if (deaths.size() == 1) {
            System.out.println("夜晚結果：玩家 " + deaths.get(0) + " 被淘汰。");
            return deaths.get(0);
        }

        System.out.println("夜晚結果：以下玩家被淘汰 " + deaths);
        return deaths.get(0);
    }

    private static void applyNightAttack(List<Player> players,
                                         List<Integer> deaths,
                                         int targetId,
                                         Integer guardTarget,
                                         String sourceName) {
        if (guardTarget != null && targetId == guardTarget.intValue()) {
            System.out.println("守護生效：" + sourceName + " 的攻擊被擋下。");
            return;
        }

        Player victim = getPlayerById(players, targetId);
        if (victim != null && victim.isAlive() && !deaths.contains(victim.getId())) {
            victim.kill();
            deaths.add(victim.getId());
        }
    }

    private static void runDayPhase(List<Player> players, Scanner scanner, Integer nightVictim) {
        System.out.println();
        System.out.println("--- 白天階段 ---");
        if (nightVictim == null) {
            System.out.println("公告：昨晚無人死亡。");
        } else {
            System.out.println("公告：昨晚玩家 " + nightVictim + " 死亡。");
        }

        printAlivePlayers(players);
        List<Player> alivePlayers = getAlivePlayers(players);
        Map<Integer, Integer> voteCount = new HashMap<>();

        for (Player voter : alivePlayers) {
            int voteTarget = readAliveTarget(scanner,
                    players,
                    "玩家 " + voter.getId() + "，請輸入投票玩家編號：",
                    false,
                    null);
            voteCount.put(voteTarget, voteCount.getOrDefault(voteTarget, 0) + 1);
        }

        int maxVotes = 0;
        List<Integer> topTargets = new ArrayList<>();
        for (Map.Entry<Integer, Integer> entry : voteCount.entrySet()) {
            int targetId = entry.getKey();
            int count = entry.getValue();
            if (count > maxVotes) {
                maxVotes = count;
                topTargets.clear();
                topTargets.add(targetId);
            } else if (count == maxVotes) {
                topTargets.add(targetId);
            }
        }

        if (topTargets.size() != 1) {
            System.out.println("投票平手，今天無人被淘汰。");
            return;
        }

        int eliminatedId = topTargets.get(0);
        Player eliminated = getPlayerById(players, eliminatedId);
        eliminated.kill();
        System.out.println("投票結果：玩家 " + eliminatedId + " 被淘汰。");
    }

    private static boolean checkWinCondition(List<Player> players) {
        int aliveGood = countAliveByCamp(players, Camp.GOOD);
        int aliveBad = countAliveByCamp(players, Camp.BAD);
        int aliveNeutral = countAliveByCamp(players, Camp.NEUTRAL);

        if (aliveNeutral > 0 && aliveGood == 0 && aliveBad == 0) {
            System.out.println();
            System.out.println("中立陣營獲勝！場上只剩下中立角色。");
            return true;
        }

        if (aliveBad == 0 && aliveNeutral == 0 && aliveGood > 0) {
            System.out.println();
            System.out.println("好人陣營獲勝！所有壞人與中立皆已出局。");
            return true;
        }

        if (aliveGood == 0 && aliveNeutral == 0 && aliveBad > 0) {
            System.out.println();
            System.out.println("壞人陣營獲勝！所有好人與中立皆已出局。");
            return true;
        }

        if (aliveBad > 0 && aliveBad >= aliveGood + aliveNeutral) {
            System.out.println();
            System.out.println("壞人陣營獲勝！壞人已取得人數壓制。");
            return true;
        }

        return false;
    }

    private static int readIntInRange(Scanner scanner, String prompt, int min, int max) {
        while (true) {
            System.out.print(prompt);
            String line = scanner.nextLine().trim();
            try {
                int value = Integer.parseInt(line);
                if (value >= min && value <= max) {
                    return value;
                }
            } catch (NumberFormatException ignored) {
                // Continue prompt loop.
            }
            System.out.println("輸入錯誤，請輸入 " + min + " 到 " + max + " 的整數。");
        }
    }

    private static int readAliveTarget(Scanner scanner,
                                       List<Player> players,
                                       String prompt,
                                       boolean rejectRole,
                                       Role rejectedRole) {
        return readAliveTarget(scanner, players, prompt, rejectRole, rejectedRole, -1);
    }

    private static int readAliveTarget(Scanner scanner,
                                       List<Player> players,
                                       String prompt,
                                       boolean rejectRole,
                                       Role rejectedRole,
                                       int excludedPlayerId) {
        while (true) {
            System.out.print(prompt);
            String line = scanner.nextLine().trim();
            try {
                int id = Integer.parseInt(line);
                Player target = getPlayerById(players, id);
                if (target == null || !target.isAlive()) {
                    System.out.println("目標必須是存活玩家。");
                    continue;
                }
                if (excludedPlayerId > 0 && id == excludedPlayerId) {
                    System.out.println("你不能選擇自己。");
                    continue;
                }
                if (rejectRole && target.getRole() == rejectedRole) {
                    System.out.println("此目標不符合規則，請重新選擇。");
                    continue;
                }
                return id;
            } catch (NumberFormatException ignored) {
                System.out.println("輸入錯誤，請輸入有效的玩家編號。");
            }
        }
    }

    private static Player getPlayerById(List<Player> players, int id) {
        for (Player player : players) {
            if (player.getId() == id) {
                return player;
            }
        }
        return null;
    }

    private static int countAliveByRole(List<Player> players, Role role) {
        int count = 0;
        for (Player player : players) {
            if (player.isAlive() && player.getRole() == role) {
                count++;
            }
        }
        return count;
    }

    private static int countAlivePlayers(List<Player> players) {
        int count = 0;
        for (Player player : players) {
            if (player.isAlive()) {
                count++;
            }
        }
        return count;
    }

    private static boolean hasAliveRole(List<Player> players, Role role) {
        return countAliveByRole(players, role) > 0;
    }

    private static int countAliveByCamp(List<Player> players, Camp camp) {
        int count = 0;
        for (Player player : players) {
            if (player.isAlive() && getCamp(player.getRole()) == camp) {
                count++;
            }
        }
        return count;
    }

    private static List<Player> getAlivePlayers(List<Player> players) {
        List<Player> alive = new ArrayList<>();
        for (Player player : players) {
            if (player.isAlive()) {
                alive.add(player);
            }
        }
        return alive;
    }

    private static void printAlivePlayers(List<Player> players) {
        System.out.println("目前存活玩家：");
        for (Player player : players) {
            if (player.isAlive()) {
                System.out.println("- 玩家 " + player.getId());
            }
        }
    }

    private static String roleName(Role role) {
        switch (role) {
            case WEREWOLF:
                return "狼人";
            case SEER:
                return "預言家";
            case GUARD:
                return "守衛";
            case ASSASSIN:
                return "中立刺客";
            default:
                return "村民";
        }
    }

    private static String roleDescription(Role role) {
        switch (role) {
            case WEREWOLF:
                return "夜晚技能：選擇 1 名目標進行擊殺。";
            case SEER:
                return "夜晚技能：查驗 1 名玩家所屬陣營。";
            case GUARD:
                return "夜晚技能：守護 1 名玩家避免被刀。";
            case ASSASSIN:
                return "夜晚技能：可擊殺 1 名其他玩家，目標是成為場上唯一陣營。";
            default:
                return "無夜晚技能，白天參與投票。";
        }
    }

    private static Camp getCamp(Role role) {
        switch (role) {
            case WEREWOLF:
                return Camp.BAD;
            case ASSASSIN:
                return Camp.NEUTRAL;
            default:
                return Camp.GOOD;
        }
    }

    private static String campName(Camp camp) {
        switch (camp) {
            case GOOD:
                return "好人陣營";
            case BAD:
                return "壞人陣營";
            default:
                return "中立陣營";
        }
    }

    private static void printFinalRoles(List<Player> players) {
        System.out.println();
        System.out.println("=== 最終身份公開 ===");
        for (Player player : players) {
            System.out.println(player.getPublicInfo()
                    + " 身分：" + roleName(player.getRole())
                    + "（" + campName(getCamp(player.getRole())) + "）");
        }
    }

}
