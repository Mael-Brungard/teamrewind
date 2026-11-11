package fr.teamrewind;

import java.util.List;
import net.minecraftforge.common.ForgeConfigSpec;

public final class Config {
    private Config() {}

    public static final ForgeConfigSpec COMMON_SPEC;
    public static final ForgeConfigSpec CLIENT_SPEC;

    // ---- Client (config/teamrewind-client.toml) ----
    public static final ForgeConfigSpec.BooleanValue SHOW_HUD;
    public static final ForgeConfigSpec.ConfigValue<String> HUD_STYLE;
    public static final ForgeConfigSpec.ConfigValue<String> LANGUAGE;
    public static final ForgeConfigSpec.DoubleValue UI_VOLUME;
    public static final ForgeConfigSpec.DoubleValue AMBIENCE_VOLUME;
    public static final ForgeConfigSpec.DoubleValue HEARTBEAT_VOLUME;
    public static final ForgeConfigSpec.BooleanValue LOW_HEALTH_FX;
    public static final ForgeConfigSpec.DoubleValue LOW_HEALTH_FX_SECONDS;
    public static final ForgeConfigSpec.BooleanValue SHOW_QUEST;
    public static final ForgeConfigSpec.BooleanValue SHOW_COMPASS;
    public static final ForgeConfigSpec.BooleanValue BLOOD_OVERLAY;
    public static final ForgeConfigSpec.BooleanValue SCREEN_SHAKE;
    public static final ForgeConfigSpec.BooleanValue VHS_NOISE;
    public static final ForgeConfigSpec.BooleanValue JUMPSCARES;
    public static final ForgeConfigSpec.BooleanValue REDUCE_FLASHING;
    public static final ForgeConfigSpec.BooleanValue DIRECTOR_POPUP;
    public static final ForgeConfigSpec.BooleanValue DIRECTOR_CHAT;
    public static final ForgeConfigSpec.DoubleValue DIRECTOR_VOLUME;
    public static final ForgeConfigSpec.BooleanValue TITLE_ENABLED;
    public static final ForgeConfigSpec.ConfigValue<String> TITLE_PACK_NAME;
    public static final ForgeConfigSpec.ConfigValue<String> TITLE_PACK_VERSION;
    public static final ForgeConfigSpec.ConfigValue<String> TITLE_TAGLINE;
    public static final ForgeConfigSpec.ConfigValue<String> TITLE_SERVER_NAME;
    public static final ForgeConfigSpec.ConfigValue<String> TITLE_SERVER_ADDRESS;
    public static final ForgeConfigSpec.BooleanValue TITLE_HIDE_REALMS;
    public static final ForgeConfigSpec.BooleanValue TITLE_DIRECTOR_LINES;
    public static final ForgeConfigSpec.BooleanValue TITLE_AMBIENCE;

    // ---- Serveur (config/teamrewind-common.toml) ----
    public static final ForgeConfigSpec.BooleanValue SHARED_HEALTH;
    public static final ForgeConfigSpec.DoubleValue SHARED_MAX_HEALTH;
    public static final ForgeConfigSpec.BooleanValue SCALE_REGEN;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> WORLD_RULES;
    public static final ForgeConfigSpec.ConfigValue<String> WORLD_DIFFICULTY;
    public static final ForgeConfigSpec.BooleanValue LOCK_DIFFICULTY;
    public static final ForgeConfigSpec.BooleanValue QUEST_ENABLED;
    public static final ForgeConfigSpec.BooleanValue END_RUN_ON_VICTORY;
    public static final ForgeConfigSpec.IntValue VICTORY_DELAY_SECONDS;
    public static final ForgeConfigSpec.IntValue MIN_RUN_SECONDS;
    public static final ForgeConfigSpec.BooleanValue ENABLE_WORLD_RESET;
    public static final ForgeConfigSpec.BooleanValue ARCHIVE_OLD_WORLD;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> PRESERVED_FOLDERS;
    public static final ForgeConfigSpec.IntValue RESTART_COUNTDOWN_SECONDS;
    public static final ForgeConfigSpec.IntValue VOTE_TIMEOUT_SECONDS;
    public static final ForgeConfigSpec.BooleanValue WAIT_FOR_PLAYERS;
    public static final ForgeConfigSpec.IntValue WAIT_TIMEOUT_SECONDS;
    public static final ForgeConfigSpec.IntValue START_COUNTDOWN_SECONDS;
    public static final ForgeConfigSpec.IntValue WAIT_RADIUS;
    public static final ForgeConfigSpec.IntValue SPAWN_PROTECTION_SECONDS;

    public static final ForgeConfigSpec.BooleanValue PHONE_ENABLED;
    public static final ForgeConfigSpec.BooleanValue PHONE_REQUIRED;
    public static final ForgeConfigSpec.BooleanValue PHONE_KEEP;
    public static final ForgeConfigSpec.BooleanValue PHONE_LEGACY;
    public static final ForgeConfigSpec.BooleanValue PHONE_CALLS;
    public static final ForgeConfigSpec.BooleanValue PHONE_GROUPS;
    public static final ForgeConfigSpec.BooleanValue PHONE_PHOTOS;
    public static final ForgeConfigSpec.BooleanValue PHONE_VOICE_MESSAGES;
    public static final ForgeConfigSpec.IntValue PHONE_CALL_MODE;
    public static final ForgeConfigSpec.IntValue PHONE_RING_SECONDS;
    public static final ForgeConfigSpec.IntValue PHONE_GROUP_MAX;
    public static final ForgeConfigSpec.IntValue PHONE_MAX_PHOTOS;
    public static final ForgeConfigSpec.IntValue PHONE_PHOTO_MAX_KB;
    public static final ForgeConfigSpec.IntValue PHONE_VOICE_MAX_SECONDS;

    public static final ForgeConfigSpec.BooleanValue REWARDS_ENABLED;
    public static final ForgeConfigSpec.IntValue REWARDS_PERCENT;
    public static final ForgeConfigSpec.BooleanValue EXPERIMENTS_ENABLED;
    public static final ForgeConfigSpec.IntValue EXPERIMENTS_FIRST_DELAY_MINUTES;
    public static final ForgeConfigSpec.IntValue EXPERIMENTS_GAP_MINUTES;
    public static final ForgeConfigSpec.IntValue EXPERIMENTS_PER_RUN;
    public static final ForgeConfigSpec.IntValue EXPERIMENTS_GIVE_UP_MINUTES;
    public static final ForgeConfigSpec.BooleanValue COMPASS_ENABLED;

    public static final ForgeConfigSpec.BooleanValue SCARES_ENABLED;
    public static final ForgeConfigSpec.IntValue SCARE_MIN_SECONDS;
    public static final ForgeConfigSpec.IntValue SCARE_MAX_SECONDS;
    public static final ForgeConfigSpec.IntValue SCARE_INTENSITY;
    public static final ForgeConfigSpec.BooleanValue SCARE_DARKNESS;
    public static final ForgeConfigSpec.BooleanValue SCARE_FAKE_CHAT;
    public static final ForgeConfigSpec.BooleanValue SCARE_SOUNDS;

    public static final ForgeConfigSpec.BooleanValue DIRECTOR_ENABLED;
    public static final ForgeConfigSpec.BooleanValue DIRECTOR_TUTORIAL;
    public static final ForgeConfigSpec.BooleanValue DIRECTOR_ROASTS;
    public static final ForgeConfigSpec.IntValue DIRECTOR_FREQUENCY;
    public static final ForgeConfigSpec.IntValue DIRECTOR_GAP_SECONDS;
    public static final ForgeConfigSpec.IntValue DIRECTOR_MAX_ROASTS;

    public static final ForgeConfigSpec.IntValue REPLAY_SECONDS;
    public static final ForgeConfigSpec.IntValue RECORD_RADIUS;
    public static final ForgeConfigSpec.IntValue END_HOLD_SECONDS;
    public static final ForgeConfigSpec.IntValue MAX_REPLAY_KILOBYTES;

    static {
        ForgeConfigSpec.Builder common = new ForgeConfigSpec.Builder();

        common.push("reset");
        ENABLE_WORLD_RESET = common
                .comment("Si true : apres le vote, le serveur s'arrete et SUPPRIME le contenu du dossier du monde.",
                        "Necessite le script scripts/start-loop.sh (ou .bat) pour relancer le serveur.")
                .define("enableWorldReset", true);
        ARCHIVE_OLD_WORLD = common
                .comment("Si true : l'ancien monde est deplace dans rewind-archive/ au lieu d'etre supprime.")
                .define("archiveOldWorld", false);
        PRESERVED_FOLDERS = common
                .comment("Dossiers a l'interieur du monde qui ne sont JAMAIS supprimes lors du reset.",
                        "Par defaut : tes datapacks et les configs serveur des mods (world/serverconfig).")
                .defineListAllowEmpty("preservedFolders", List.of("datapacks", "serverconfig"), o -> o instanceof String);
        RESTART_COUNTDOWN_SECONDS = common
                .comment("Compte a rebours (secondes) entre le dernier vote et l'arret du serveur.")
                .defineInRange("restartCountdownSeconds", 5, 0, 60);
        VOTE_TIMEOUT_SECONDS = common
                .comment("Redemarre automatiquement apres ce delai si tout le monde n'a pas vote. 0 = jamais.",
                        "(Un op peut aussi forcer avec /rewind force.)")
                .defineInRange("voteTimeoutSeconds", 0, 0, 3600);
        common.pop();

        common.push("respawn");
        WAIT_FOR_PLAYERS = common
                .comment("Si true : apres le reset, le nouveau monde reste fige (spectateurs) tant que tous les joueurs",
                        "d'avant le reset ne sont pas reconnectes, puis tout le monde demarre en meme temps.")
                .define("waitForPlayers", true);
        WAIT_TIMEOUT_SECONDS = common
                .comment("Temps maximum d'attente (secondes) avant de demarrer meme s'il manque des joueurs.")
                .defineInRange("waitTimeoutSeconds", 90, 10, 600);
        START_COUNTDOWN_SECONDS = common
                .comment("Compte a rebours (secondes) affiche a tout le monde juste avant le depart, quand tous les joueurs",
                        "sont la (ou que le delai d'attente est ecoule). Les joueurs sont alors poses au sol, en lieu sur.",
                        "0 = depart immediat.")
                .defineInRange("startCountdownSeconds", 3, 0, 10);
        WAIT_RADIUS = common
                .comment("Pendant l'attente, les joueurs (spectateurs) ne peuvent pas s'eloigner de plus de ce nombre de blocs",
                        "du point de depart : ils sont ramenes, pour ne pas explorer ni charger le monde avant le depart.")
                .defineInRange("waitRadius", 24, 8, 128);
        SPAWN_PROTECTION_SECONDS = common
                .comment("Apres le depart, les degats de chute et d'etouffement sont ignores pendant ce temps (secondes),",
                        "au cas ou le point de depart serait mal place. 0 = aucune protection.")
                .defineInRange("spawnProtectionSeconds", 6, 0, 60);
        common.pop();

        common.push("phone");
        PHONE_ENABLED = common
                .comment("Le telephone de Team Rewind (objet teamrewind:phone) : numero fixe par joueur, contacts, messages, groupes,",
                        "photos, messages vocaux et appels (la voix passe par Simple Voice Chat, s'il est installe).",
                        "false = pas de telephone du tout.")
                .define("enabled", true);
        PHONE_REQUIRED = common
                .comment("Si true : chaque joueur a TOUJOURS un telephone dans son inventaire. S'il le perd (jete, coffre, lave...),",
                        "le Directeur lui en rend un (le meme numero) au bout de quelques secondes.")
                .define("required", true);
        PHONE_KEEP = common
                .comment("Si true : les numeros, contacts, groupes, conversations et photos sont gardes d'une run a l'autre",
                        "(ils sont stockes dans teamrewind/phone/, hors du monde).",
                        "false = le telephone repart de zero a chaque reset du monde.")
                .define("keepAcrossResets", true);
        PHONE_LEGACY = common
                .comment("Ancien mode : utiliser le mod CrazyPhone a la place du telephone de Team Rewind.",
                        "Team Rewind se contente alors de rendre les telephones CrazyPhone perdus et de garder leurs donnees.",
                        "Deconseille : retire CrazyPhone du modpack et laisse cette option a false.")
                .define("useCrazyPhone", false);
        PHONE_CALLS = common
                .comment("Autorise les appels (sonnerie + voix via Simple Voice Chat).")
                .define("calls", true);
        PHONE_GROUPS = common
                .comment("Autorise les groupes de discussion (et les appels de groupe).")
                .define("groups", true);
        PHONE_PHOTOS = common
                .comment("Autorise l'appareil photo, la galerie et l'envoi de photos.")
                .define("photos", true);
        PHONE_VOICE_MESSAGES = common
                .comment("Autorise les messages vocaux (enregistres avec le micro du joueur).")
                .define("voiceMessages", true);
        PHONE_CALL_MODE = common
                .comment("Voix des appels au decrochage : 0 = ferme (seuls les participants s'entendent, personne d'autre),",
                        "1 = normal (seuls les participants vous entendent, mais vous entendez aussi les bruits autour de vous),",
                        "2 = ouvert (les joueurs a cote entendent aussi la conversation). Chacun peut ensuite changer pendant l'appel.")
                .defineInRange("callVoiceMode", 1, 0, 2);
        PHONE_RING_SECONDS = common
                .comment("Duree de la sonnerie avant un appel manque (secondes).")
                .defineInRange("ringSeconds", 30, 5, 120);
        PHONE_GROUP_MAX = common
                .comment("Nombre maximum de membres dans un groupe.")
                .defineInRange("groupMaxMembers", 12, 2, 40);
        PHONE_MAX_PHOTOS = common
                .comment("Photos gardees dans la galerie de chaque joueur (les plus anciennes, hors favorites, disparaissent).")
                .defineInRange("maxPhotos", 100, 5, 1000);
        PHONE_PHOTO_MAX_KB = common
                .comment("Taille maximale d'une photo envoyee au serveur (Ko).")
                .defineInRange("photoMaxKb", 300, 50, 900);
        PHONE_VOICE_MAX_SECONDS = common
                .comment("Duree maximale d'un message vocal (secondes).")
                .defineInRange("voiceMessageMaxSeconds", 20, 3, 60);
        common.pop();

        common.push("rewards");
        REWARDS_ENABLED = common
                .comment("Recompenses de palier : a chaque acte de la quete du Dragon, le joueur qui le franchit recoit un petit coup de pouce",
                        "(pommes, or, potions, pommes en or). Elles aident sans rendre la partie facile.",
                        "Concerne aussi les recompenses des experiences du Directeur : elles vont a celui qui les reussit,",
                        "pas a toute l'equipe.")
                .define("enabled", true);
        REWARDS_PERCENT = common
                .comment("Quantite des recompenses, en pourcentage de la valeur par defaut (100 = normal, 50 = moitie moins,",
                        "200 = le double). Au moins 1 de chaque objet tant que ce n'est pas 0. 0 = aucune recompense.")
                .defineInRange("amountPercent", 100, 0, 300);
        common.pop();

        common.push("experiments");
        EXPERIMENTS_ENABLED = common
                .comment("Les experiences du Directeur : des quetes annexes, proposees SEULEMENT quand l'equipe en a besoin",
                        "(faim, blessures sans rien pour se soigner, noir complet sans torche). Il demande alors une experience",
                        "(dormir, elever un animal, tuer des monstres, reunir des objets...) contre un petit depannage, qui va a celui",
                        "qui la reussit. Une seule a la fois. /rewind experiment pour voir l'experience en cours.")
                .define("enabled", true);
        EXPERIMENTS_FIRST_DELAY_MINUTES = common
                .comment("Minutes de jeu avant que le Directeur commence a surveiller les besoins de l'equipe.")
                .defineInRange("firstDelayMinutes", 8, 0, 120);
        EXPERIMENTS_GAP_MINUTES = common
                .comment("Minutes de repit minimum entre la fin d'une experience et la possible annonce de la suivante.")
                .defineInRange("gapMinutes", 10, 0, 120);
        EXPERIMENTS_PER_RUN = common
                .comment("Nombre maximum d'experiences que le Directeur peut proposer par run (tirees au sort parmi les quinze",
                        "existantes, un peu de chaque besoin). Il n'en propose qu'une quand l'equipe en a besoin : souvent moins.")
                .defineInRange("perRun", 5, 1, 15);
        EXPERIMENTS_GIVE_UP_MINUTES = common
                .comment("Minutes de jeu au bout desquelles le Directeur abandonne une experience que personne ne reussit",
                        "(il passe a la suivante, sans recompense). 0 = jamais : l'equipe peut aussi taper /rewind experiment skip.")
                .defineInRange("giveUpMinutes", 25, 0, 240);
        common.pop();

        common.push("compass");
        COMPASS_ENABLED = common
                .comment("La boussole des coequipiers : le serveur envoie la position des joueurs en vie (deux fois par seconde) et",
                        "chacun voit, sur sa barre d'experience, un petit point de couleur par coequipier qui indique dans quelle",
                        "direction il se trouve. Utile pour se retrouver. false = pas de boussole pour personne (aucune position",
                        "n'est envoyee).")
                .define("enabled", true);
        common.pop();

        common.push("health");
        SHARED_HEALTH = common
                .comment("Si true : ce mod gere la barre de vie PARTAGEE (tous les joueurs ont les memes PV).",
                        "Mets false si tu gardes ton autre mod de synchro des PV (sinon les deux se battent).")
                .define("enableSharedHealth", true);
        SHARED_MAX_HEALTH = common
                .comment("PV de la barre partagee (20 = 10 coeurs).")
                .defineInRange("sharedMaxHealth", 20.0, 2.0, 200.0);
        SCALE_REGEN = common
                .comment("Si true : la regeneration NATURELLE est divisee par le nombre de joueurs,",
                        "sinon 4 joueurs regenereraient 4 fois plus vite qu'un seul.",
                        "Sans effet quand la regeneration naturelle est coupee (gamerule naturalRegeneration=false) :",
                        "les pommes dorees et les potions soignent alors toujours leur valeur entiere.")
                .define("scaleRegenByPlayers", true);
        common.pop();

        common.push("world");
        WORLD_RULES = common
                .comment("Regles de jeu (gamerules) reappliquees a chaque demarrage du serveur et au debut de chaque run.",
                        "Un monde neuf perd les gamerules du precedent (level.dat est supprime) : celles-ci les remettent.",
                        "Format : \"nom=valeur\". Par defaut, la regeneration naturelle est coupee :",
                        "on ne se soigne qu'avec des pommes dorees, des potions, etc.",
                        "Exemples : \"naturalRegeneration=false\", \"doInsomnia=false\", \"playersSleepingPercentage=0\".",
                        "Liste vide ([]) = n'impose rien. Une regle inconnue est signalee dans les logs et ignoree.")
                .defineListAllowEmpty("rules", List.of("naturalRegeneration=false"),
                        o -> o instanceof String s && s.indexOf('=') > 0);
        WORLD_DIFFICULTY = common
                .comment("Difficulte imposee a chaque demarrage du serveur et au debut de chaque run (un monde neuf repart",
                        "avec celle de server.properties). Par defaut \"hard\" : un maximum de monstres, et ils font plus mal.",
                        "Valeurs : \"peaceful\", \"easy\", \"normal\", \"hard\". Chaine vide = ne rien imposer.")
                .define("difficulty", "hard", o -> o instanceof String s
                        && (s.isEmpty() || s.equalsIgnoreCase("peaceful") || s.equalsIgnoreCase("easy")
                        || s.equalsIgnoreCase("normal") || s.equalsIgnoreCase("hard")));
        LOCK_DIFFICULTY = common
                .comment("Si true : la difficulte ci-dessus est remise toute seule si quelqu'un la change en jeu (/difficulty),",
                        "verifiee toutes les 10 secondes. false = elle n'est imposee qu'au demarrage et a chaque nouvelle run.")
                .define("lockDifficulty", true);
        common.pop();

        common.push("quest");
        QUEST_ENABLED = common
                .comment("La quete du Dragon : neuf actes (fer, diamant, Nether, forteresse, bâton de Blaze, Oeil d'Ender, forteresse",
                        "enterree, l'End, le Dragon) suivis pour toute l'equipe, et qui comptent dans la note de la run.",
                        "false = retour a l'ancienne notation (conduite seule) et plus de suivi d'objectif.")
                .define("enabled", true);
        END_RUN_ON_VICTORY = common
                .comment("Si true : quand le Dragon meurt, la run se termine en VICTOIRE (replay des derniers instants,",
                        "note finale, vote pour recommencer un monde neuf). false = l'equipe peut continuer a jouer ; la run",
                        "ne se terminera qu'a sa mort, avec la victoire comptee dans sa note.")
                .define("endRunOnVictory", true);
        VICTORY_DELAY_SECONDS = common
                .comment("Delai (secondes) entre la mort du Dragon et l'ecran de victoire : le temps de le voir mourir",
                        "et de ramasser l'experience. Sans effet si endRunOnVictory = false.")
                .defineInRange("victoryDelaySeconds", 12, 0, 120);
        common.pop();

        common.push("horror");
        SCARES_ENABLED = common
                .comment("Le Directeur de la Peur : pendant la partie, de petites frayeurs surviennent au hasard",
                        "(pas dans le dos, coups sur une porte, boite a musique, noirceur, faux messages, ecran qui gresille...).",
                        "Aucune ne fait de degats. false = aucune frayeur.")
                .define("enableScares", true);
        SCARE_MIN_SECONDS = common
                .comment("Delai minimum (secondes) entre deux frayeurs pour un joueur.")
                .defineInRange("scareMinSeconds", 150, 20, 3600);
        SCARE_MAX_SECONDS = common
                .comment("Delai maximum (secondes) entre deux frayeurs pour un joueur. Plus la vie de l'equipe est basse,",
                        "plus ca se rapproche du minimum.")
                .defineInRange("scareMaxSeconds", 420, 30, 7200);
        SCARE_INTENSITY = common
                .comment("1 = discret (sons lointains), 2 = normal, 3 = cauchemar (flashs, cris, noirceur plus longue).")
                .defineInRange("scareIntensity", 2, 1, 3);
        SCARE_DARKNESS = common
                .comment("Autorise l'effet Noirceur (ecran qui s'assombrit comme face au Warden) pendant quelques secondes.",
                        "Jamais declenche quand un monstre hostile est proche.")
                .define("scareDarkness", true);
        SCARE_FAKE_CHAT = common
                .comment("Autorise les faux messages dans le chat (\"???\" : \"Je vous vois.\").")
                .define("scareFakeChat", true);
        SCARE_SOUNDS = common
                .comment("Autorise les sons dans le dos du joueur (pas, grattements, coups, boite a musique).")
                .define("scareSounds", true);
        common.pop();

        common.push("director");
        DIRECTOR_ENABLED = common
                .comment("Le Directeur : un docteur fou qui s'adresse aux joueurs dans une petite bulle pixel-art.",
                        "Il est discret : il n'intervient que pour une nouveaute ou pour se moquer d'une erreur.",
                        "/rewind story lance sa visite guidee du mod (a la demande). false = il ne dit plus rien du tout.")
                .define("enableDirector", true);
        DIRECTOR_TUTORIAL = common
                .comment("Les astuces de decouverte (accueil, regle des soins, premier replay, vote, renaissance) : une seule fois par joueur,",
                        "gardees dans teamrewind/director.json (elles survivent aux resets du monde).",
                        "Un joueur peut les couper avec /rewind director skip, ou les revoir avec /rewind director again.",
                        "La visite guidee /rewind story marche meme si c'est desactive.")
                .define("tutorial", true);
        DIRECTOR_ROASTS = common
                .comment("Les piques : quand la vie est basse, apres un gros coup ou un tir ami,",
                        "et la critique de la run a la mort de l'equipe.")
                .define("roasts", true);
        DIRECTOR_FREQUENCY = common
                .comment("1 = rare (il se tait le plus souvent), 2 = normal, 3 = bavard.",
                        "Chance qu'un evenement declenche une pique (les delais ci-dessous s'appliquent toujours).")
                .defineInRange("frequency", 2, 1, 3);
        DIRECTOR_GAP_SECONDS = common
                .comment("Delai minimum (secondes) entre deux piques pour toute l'equipe.")
                .defineInRange("roastGapSeconds", 240, 30, 3600);
        DIRECTOR_MAX_ROASTS = common
                .comment("Nombre maximum de piques pendant une run (hors astuces, actes de la quete et critique de fin de run).")
                .defineInRange("maxRoastsPerRun", 5, 0, 100);
        common.pop();

        common.push("stats");
        MIN_RUN_SECONDS = common
                .comment("Une run plus courte que ca (tests avec /rewind test...) est marquee \"essai\" :",
                        "visible dans l'historique mais exclue des classements.")
                .defineInRange("minRunSeconds", 30, 0, 600);
        common.pop();

        common.push("replay");
        REPLAY_SECONDS = common
                .comment("Duree (secondes) du replay : le serveur garde ce temps en memoire avant la mort.")
                .defineInRange("replaySeconds", 15, 5, 60);
        RECORD_RADIUS = common
                .comment("Rayon (blocs) autour de chaque joueur dans lequel les entites sont enregistrees.")
                .defineInRange("recordRadius", 64, 16, 128);
        END_HOLD_SECONDS = common
                .comment("Pause (secondes) sur la derniere image avant que le replay reboucle tout seul.")
                .defineInRange("endHoldSeconds", 3, 0, 20);
        MAX_REPLAY_KILOBYTES = common
                .comment("Taille maximale (Ko, compresse) du replay envoye a chaque joueur.",
                        "Si c'est trop gros, le debut du replay est raccourci.")
                .defineInRange("maxReplayKilobytes", 3072, 256, 16384);
        common.pop();

        COMMON_SPEC = common.build();

        ForgeConfigSpec.Builder client = new ForgeConfigSpec.Builder();
        SHOW_HUD = client
                .comment("Affiche le suivi de run (temps, PV perdus, notes) en haut a gauche pendant la partie.")
                .define("showHud", true);
        HUD_STYLE = client
                .comment("Aspect du suivi de run : \"minimal\" (defaut) = une petite ligne discrete (temps, PV perdus, note) et",
                        "l'objectif en cours ; \"full\" = le panneau complet avec une ligne par joueur.")
                .define("hudStyle", "minimal", o -> o instanceof String s
                        && (s.equalsIgnoreCase("minimal") || s.equalsIgnoreCase("full")));
        SHOW_QUEST = client
                .comment("Affiche sous le suivi de run l'objectif en cours (la quete du Dragon) et les etapes deja franchies.")
                .define("showQuest", true);
        SHOW_COMPASS = client
                .comment("Affiche sur la barre d'experience un petit point de couleur par coequipier, qui indique sa direction",
                        "(la barre garde son role : les points se posent par-dessus). Rien n'est ecrit ailleurs a l'ecran.")
                .define("showCompass", true);
        LANGUAGE = client
                .comment("Langue des textes du mod (interface, Directeur, messages) : \"fr\" = francais (defaut), \"en\" = anglais,",
                        "\"auto\" = suit la langue du jeu (francais ou anglais ; anglais pour toute autre langue).",
                        "Les noms des touches dans Options > Controles suivent toujours la langue du jeu.")
                .define("language", "fr", o -> o instanceof String s
                        && (s.equalsIgnoreCase("fr") || s.equalsIgnoreCase("en") || s.equalsIgnoreCase("auto")));
        client.push("audio");
        UI_VOLUME = client
                .comment("Volume des sons d'interface (clics, survol, tampon, cloche...). 0 = muet.")
                .defineInRange("uiVolume", 1.0, 0.0, 2.0);
        AMBIENCE_VOLUME = client
                .comment("Volume de la nappe sonore angoissante pendant le replay et les statistiques. 0 = aucune.")
                .defineInRange("ambienceVolume", 0.45, 0.0, 1.0);
        HEARTBEAT_VOLUME = client
                .comment("Volume du battement de coeur quand la vie de l'equipe est basse. 0 = aucun.")
                .defineInRange("heartbeatVolume", 0.8, 0.0, 1.0);
        client.pop();

        client.push("fx");
        LOW_HEALTH_FX = client
                .comment("Vignette rouge qui pulse, battements de coeur et ecran qui se ternit quand la vie de l'equipe est basse.")
                .define("lowHealthEffects", true);
        LOW_HEALTH_FX_SECONDS = client
                .comment("Combien de temps (secondes) les effets de vie basse restent a pleine intensite apres un coup ou quand",
                        "la vie vient de passer sous le seuil. Ensuite ils s'estompent en quelques secondes (il ne reste qu'un",
                        "filet rouge discret, sans son) pour laisser jouer : la vie ne remonte qu'avec des pommes dorees ou des potions.",
                        "Un nouveau coup les rallume. 0 = ils ne s'allument jamais, 60 = presque jamais estompes.")
                .defineInRange("lowHealthEffectSeconds", 4.0, 0.0, 60.0);
        BLOOD_OVERLAY = client
                .comment("Eclaboussures de sang sur l'ecran quand l'equipe encaisse un coup.")
                .define("bloodOverlay", true);
        SCREEN_SHAKE = client
                .comment("Tremblement de camera quand l'equipe encaisse un coup ou pendant une frayeur.")
                .define("screenShake", true);
        VHS_NOISE = client
                .comment("Neige, lignes de balayage et vignette sur l'ecran de replay (style camescope).")
                .define("vhsNoise", true);
        JUMPSCARES = client
                .comment("Rares surprises-chocs (une image qui surgit avec un cri) dans les menus. Tres occasionnel.")
                .define("jumpscares", true);
        REDUCE_FLASHING = client
                .comment("Accessibilite : supprime les flashs, le clignotement, le tremblement et les jumpscares.")
                .define("reduceFlashing", false);
        client.pop();

        client.push("director");
        DIRECTOR_POPUP = client
                .comment("Affiche la fenetre pixel-art du Directeur quand il parle. false = ses phrases n'apparaissent que dans le chat.")
                .define("popup", true);
        DIRECTOR_CHAT = client
                .comment("Garde une copie de ce que dit le Directeur dans le chat (pour relire).")
                .define("chatCopy", true);
        DIRECTOR_VOLUME = client
                .comment("Volume de sa voix (borborygmes, rire, apparition). 0 = muet.")
                .defineInRange("voiceVolume", 0.9, 0.0, 1.5);
        client.pop();

        client.push("title");
        TITLE_ENABLED = client
                .comment("Remplace l'ecran d'accueil de Minecraft par celui de Team Rewind (la salle d'observation du Directeur).",
                        "false = l'ecran d'origine. Si un autre mod ou le modpack a deja remplace l'ecran d'accueil, le sien est conserve.")
                .define("enabled", true);
        TITLE_PACK_NAME = client
                .comment("Nom du modpack, ecrit en petit sous le logo (par exemple \"Mon Modpack\"). Vide = rien.")
                .define("packName", "");
        TITLE_PACK_VERSION = client
                .comment("Version du modpack, ecrite apres son nom (par exemple \"1.2.0\"). Vide = rien.")
                .define("packVersion", "");
        TITLE_TAGLINE = client
                .comment("Phrase sous le logo. Vide = la phrase du mod (\"Une vie. Pour tous.\", suit l'option language).")
                .define("tagline", "");
        TITLE_SERVER_ADDRESS = client
                .comment("Adresse du serveur du modpack (par exemple \"jeu.exemple.fr\" ou \"jeu.exemple.fr:25566\").",
                        "Si elle est renseignee, un bouton \"Rejoindre\" apparait tout en haut du menu et se connecte directement.",
                        "Vide = pas de bouton. Ideal a mettre dans la config livree avec le modpack.")
                .define("serverAddress", "");
        TITLE_SERVER_NAME = client
                .comment("Nom du serveur affiche sur le bouton \"Rejoindre\". Vide = l'adresse.")
                .define("serverName", "");
        TITLE_HIDE_REALMS = client
                .comment("Cache le bouton Minecraft Realms du menu.")
                .define("hideRealms", true);
        TITLE_DIRECTOR_LINES = client
                .comment("Le Directeur parle sur l'ecran d'accueil (bienvenue, remarques quand on s'attarde sur un bouton).",
                        "false = il se contente de regarder.")
                .define("directorLines", true);
        TITLE_AMBIENCE = client
                .comment("Remplace la musique du menu de Minecraft par la nappe angoissante du mod (son volume : audio.ambienceVolume).",
                        "false = la musique d'origine. Avec ambienceVolume a 0, la musique d'origine reste de toute facon.")
                .define("ambience", true);
        client.pop();

        CLIENT_SPEC = client.build();
    }
}
