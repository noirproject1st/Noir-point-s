const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const OWNER_UID = "owner_123";
const SCORER_UID = "scorer_456";
const VIEWER_UID = "viewer_789";
const STRANGER_UID = "stranger_999";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

function nowPast() {
  return new Date(Date.now() - 2000);
}

test("Unauthenticated users cannot read or write any documents", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("tournaments").get());
  await assertFails(unauthDb.collection("users").doc(OWNER_UID).get());
  await assertFails(
    unauthDb.collection("tournaments").doc("t1").set({
      ownerId: OWNER_UID,
      name: "Hack Tourney",
    })
  );
});

test("User profile isolation and strict schema enforcement", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const strangerDb = testEnv.authenticatedContext(STRANGER_UID).firestore();
  const ts = nowPast();

  await assertSucceeds(
    ownerDb.collection("users").doc(OWNER_UID).set({
      userId: OWNER_UID,
      displayName: "Robiul Host",
      languageCode: "en",
      themeMode: "dark",
      learnedAliases: { "TEAM VENUM": "Team Venom" },
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Stranger cannot read or update owner's profile
  await assertFails(strangerDb.collection("users").doc(OWNER_UID).get());
  await assertFails(
    strangerDb.collection("users").doc(OWNER_UID).update({ displayName: "Pwned", updatedAt: nowPast() })
  );

  // Shadow update with ghost key fails
  await assertFails(
    ownerDb.collection("users").doc(OWNER_UID).update({
      isAdmin: true,
      updatedAt: nowPast(),
    })
  );
});

test("Tournament roles (OWNER, SCORER, VIEWER) and privacy of player IDs & screenshots", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const scorerDb = testEnv.authenticatedContext(SCORER_UID).firestore();
  const viewerDb = testEnv.authenticatedContext(VIEWER_UID).firestore();
  const strangerDb = testEnv.authenticatedContext(STRANGER_UID).firestore();
  const ts = nowPast();

  // Owner creates tournament (publicVisible = true)
  await assertSucceeds(
    ownerDb.collection("tournaments").doc("tourney_1").set({
      ownerId: OWNER_UID,
      memberUids: [OWNER_UID, SCORER_UID, VIEWER_UID],
      scorerUids: [SCORER_UID],
      roles: {
        [OWNER_UID]: "OWNER",
        [SCORER_UID]: "SCORER",
        [VIEWER_UID]: "VIEWER",
      },
      name: "Noir Championship S1",
      organizerName: "Noir Esports",
      status: "LIVE",
      publicVisible: true,
      shareCode: "NOIR2026",
      demo: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Owner creates stage, team, private player (with inGameId), and private screenshot
  await assertSucceeds(
    ownerDb.collection("tournaments").doc("tourney_1").collection("stages").doc("stage_1").set({
      ownerId: OWNER_UID,
      memberUids: [OWNER_UID, SCORER_UID, VIEWER_UID],
      scorerUids: [SCORER_UID],
      publicVisible: true,
      name: "Grand Final",
      stageType: "GRAND_FINAL",
      orderIndex: 0,
      groups: ["Group A"],
      qualifyingCount: 4,
      carryForwardPoints: false,
      matchPointEnabled: false,
      matchPointThreshold: 80,
      placementPoints: [12, 9, 8, 7, 6, 5, 4, 3, 2, 1, 0, 0],
      killPointValue: 1,
      tieBreakOrder: ["TOTAL_POINTS", "BOOYAH", "KILLS", "PLACEMENT"],
      lobbySize: 12,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    ownerDb.collection("tournaments").doc("tourney_1").collection("teams").doc("team_1").set({
      ownerId: OWNER_UID,
      memberUids: [OWNER_UID, SCORER_UID, VIEWER_UID],
      scorerUids: [SCORER_UID],
      publicVisible: true,
      name: "Phantom Squad",
      tag: "PHM",
      logoColorHex: "#8B5CF6",
      groupId: "Group A",
      stageIds: ["stage_1"],
      disqualified: false,
      playerNames: ["PHM_Blaze", "PHM_Vex"],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    ownerDb.collection("tournaments").doc("tourney_1").collection("private_players").doc("p_1").set({
      ownerId: OWNER_UID,
      scorerUids: [SCORER_UID],
      teamId: "team_1",
      teamName: "Phantom Squad",
      playerName: "PHM_Blaze",
      inGameId: "1847291044",
      roleLabel: "Rusher",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    ownerDb.collection("tournaments").doc("tourney_1").collection("private_screenshots").doc("ss_1").set({
      ownerId: OWNER_UID,
      scorerUids: [SCORER_UID],
      matchId: "match_1",
      localUri: "content://media/picker/1",
      summary: "Match 1 Bermuda result",
      createdAt: ts,
    })
  );

  // SCORER can read private player IDs & screenshots, and create a match
  await assertSucceeds(
    scorerDb.collection("tournaments").doc("tourney_1").collection("private_players").doc("p_1").get()
  );
  await assertSucceeds(
    scorerDb.collection("tournaments").doc("tourney_1").collection("private_screenshots").doc("ss_1").get()
  );
  await assertSucceeds(
    scorerDb.collection("tournaments").doc("tourney_1").collection("matches").doc("match_1").set({
      ownerId: OWNER_UID,
      memberUids: [OWNER_UID, SCORER_UID, VIEWER_UID],
      scorerUids: [SCORER_UID],
      publicVisible: true,
      stageId: "stage_1",
      groupId: "Group A",
      matchNumber: 1,
      name: "Match 1",
      mapName: "Bermuda",
      status: "COMPLETED",
      mvpPlayerName: "PHM_Blaze",
      mvpTeamId: "team_1",
      mvpReason: "Top Killer",
      screenshotCount: 1,
      results: [],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // SCORER cannot rename or delete tournament
  await assertFails(
    scorerDb.collection("tournaments").doc("tourney_1").update({ name: "Hijacked", updatedAt: nowPast() })
  );
  await assertFails(scorerDb.collection("tournaments").doc("tourney_1").delete());

  // VIEWER and public STRANGER can read public tournament, teams, and matches
  await assertSucceeds(strangerDb.collection("tournaments").doc("tourney_1").get());
  await assertSucceeds(
    strangerDb.collection("tournaments").doc("tourney_1").collection("teams").where("publicVisible", "==", true).get()
  );
  await assertSucceeds(
    viewerDb.collection("tournaments").doc("tourney_1").collection("matches").where("publicVisible", "==", true).get()
  );

  // TEST 18: VIEWER and public STRANGER MUST NOT access private player IDs or private screenshots
  await assertFails(
    viewerDb.collection("tournaments").doc("tourney_1").collection("private_players").doc("p_1").get()
  );
  await assertFails(
    strangerDb.collection("tournaments").doc("tourney_1").collection("private_players").doc("p_1").get()
  );
  await assertFails(
    strangerDb.collection("tournaments").doc("tourney_1").collection("private_screenshots").doc("ss_1").get()
  );
  await assertFails(
    viewerDb.collection("tournaments").doc("tourney_1").collection("private_screenshots").doc("ss_1").get()
  );

  // VIEWER cannot write matches or teams
  await assertFails(
    viewerDb.collection("tournaments").doc("tourney_1").collection("teams").doc("team_1").update({
      name: "Vandalized",
      updatedAt: nowPast(),
    })
  );
});

test("Co-host invite creation and secure join flow", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const scorerDb = testEnv.authenticatedContext(SCORER_UID).firestore();
  const strangerDb = testEnv.authenticatedContext(STRANGER_UID).firestore();
  const ts = nowPast();

  await assertSucceeds(
    ownerDb.collection("tournaments").doc("tourney_2").set({
      ownerId: OWNER_UID,
      memberUids: [OWNER_UID],
      scorerUids: [],
      roles: { [OWNER_UID]: "OWNER" },
      name: "Invite Test Cup",
      organizerName: "Noir",
      status: "UPCOMING",
      publicVisible: false,
      shareCode: "INV2026",
      demo: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    ownerDb.collection("invites").doc("NOIRJOIN99").set({
      tournamentId: "tourney_2",
      tournamentName: "Invite Test Cup",
      ownerId: OWNER_UID,
      role: "SCORER",
      code: "NOIRJOIN99",
      active: true,
      createdAt: ts,
    })
  );

  // Stranger cannot join without an existing active invite code
  await assertFails(
    strangerDb.collection("tournaments").doc("tourney_2").update({
      memberUids: [OWNER_UID, STRANGER_UID],
      scorerUids: [STRANGER_UID],
      roles: { [OWNER_UID]: "OWNER", [STRANGER_UID]: "SCORER" },
      lastInviteCode: "FAKECODE123",
      updatedAt: nowPast(),
    })
  );

  // Scorer can join using the real active invite code
  await assertSucceeds(
    scorerDb.collection("tournaments").doc("tourney_2").update({
      memberUids: [OWNER_UID, SCORER_UID],
      scorerUids: [SCORER_UID],
      roles: { [OWNER_UID]: "OWNER", [SCORER_UID]: "SCORER" },
      lastInviteCode: "NOIRJOIN99",
      updatedAt: nowPast(),
    })
  );
});
