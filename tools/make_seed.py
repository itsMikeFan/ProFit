import json, sys
data = {x['id']: x for x in json.load(open(sys.argv[1]))}
# key, display name, dataset id, increment kg, bodyweight, unilateral
EX = [
 ("bench","Barbell bench press","Barbell_Bench_Press_-_Medium_Grip",2.5,0,0),
 ("chest_supported_row","Chest-supported row","Lying_T-Bar_Row",5,0,0),
 ("incline_db_press","Incline dumbbell press","Incline_Dumbbell_Press",2,0,0),
 ("lat_pulldown","Lat pulldown","Wide-Grip_Lat_Pulldown",2.5,0,0),
 ("cable_lateral_raise","Cable lateral raise","Cable_Seated_Lateral_Raise",2.5,0,0),
 ("overhead_cable_triceps","Overhead cable triceps extension","Cable_Rope_Overhead_Triceps_Extension",2.5,0,0),
 ("incline_db_curl","Incline dumbbell curl","Incline_Dumbbell_Curl",2,0,0),
 ("back_squat","Barbell back squat","Barbell_Squat",5,0,0),
 ("rdl","Romanian deadlift","Romanian_Deadlift",5,0,0),
 ("leg_press","Leg press","Leg_Press",5,0,0),
 ("seated_leg_curl","Seated leg curl","Seated_Leg_Curl",5,0,0),
 ("standing_calf_raise","Standing calf raise","Standing_Calf_Raises",5,0,0),
 ("cable_crunch","Cable crunch","Cable_Crunch",2.5,0,0),
 ("db_shoulder_press","Seated dumbbell shoulder press","Dumbbell_Shoulder_Press",2,0,0),
 ("pull_up","Pull-up","Pullups",2.5,1,0),
 ("machine_chest_press","Machine chest press","Leverage_Chest_Press",5,0,0),
 ("seated_cable_row","Seated cable row","Seated_Cable_Rows",2.5,0,0),
 ("pec_deck","Pec deck","Butterfly",5,0,0),
 ("cable_fly","Cable fly","Flat_Bench_Cable_Flyes",2.5,0,0),
 ("machine_lateral_raise","Machine lateral raise",None,5,0,0),
 ("reverse_pec_deck","Reverse pec deck","Reverse_Machine_Flyes",5,0,0),
 ("ez_curl","EZ-bar curl","EZ-Bar_Curl",2.5,0,0),
 ("triceps_pushdown","Triceps pushdown","Triceps_Pushdown",2.5,0,0),
 ("hack_squat","Hack squat","Hack_Squat",5,0,0),
 ("front_squat","Front squat","Front_Barbell_Squat",5,0,0),
 ("hip_thrust","Barbell hip thrust","Barbell_Hip_Thrust",5,0,0),
 ("bulgarian_split_squat","Bulgarian split squat","Split_Squat_with_Dumbbells",2,0,1),
 ("lying_leg_curl","Lying leg curl","Lying_Leg_Curls",5,0,0),
 ("leg_extension","Leg extension","Leg_Extensions",5,0,0),
 ("seated_calf_raise","Seated calf raise","Seated_Calf_Raise",5,0,0),
 ("hanging_leg_raise","Hanging leg raise","Hanging_Leg_Raise",2.5,1,0),
]
# Library beyond the plan: machines, Smith, cables, free weights. A machine is one exercise; pin- or plate-loaded is picked
# on the workout card (data/Loading), so there are no separate plate-loaded copies.
EX += [
 # Machines: chest
 ("incline_machine_press","Incline machine chest press","Leverage_Incline_Chest_Press",5,0,0),
 ("decline_machine_press","Decline machine chest press","Leverage_Decline_Chest_Press",5,0,0),
 ("seated_dip_machine","Seated dip machine","Dip_Machine",5,0,0),
 ("smith_bench","Smith machine bench press","Smith_Machine_Bench_Press",2.5,0,0),
 ("smith_incline_bench","Smith machine incline press","Smith_Machine_Incline_Bench_Press",2.5,0,0),
 ("smith_decline_bench","Smith machine decline press","Smith_Machine_Decline_Press",2.5,0,0),
 # Machines: back
 ("machine_row","Seated machine row","Leverage_Iso_Row",5,0,0),
 ("high_row_machine","High row machine","Leverage_High_Row",5,0,0),
 ("low_row_machine","Low row machine",None,5,0,0),
 ("machine_lat_pulldown","Iso-lateral pulldown machine",None,5,0,0),
 ("pullover_machine","Pullover machine",None,5,0,0),
 ("t_bar_row","T-bar row","T-Bar_Row_with_Handle",2.5,0,0),
 ("smith_row","Smith machine row","Smith_Machine_Bent_Over_Row",2.5,0,0),
 ("back_extension","45° back extension","Hyperextensions_Back_Extensions",2.5,1,0),
 ("back_extension_machine","Back extension machine",None,5,0,0),
 ("reverse_hyper","Reverse hyperextension","Reverse_Hyperextension",5,0,0),
 # Machines: shoulders and traps
 ("machine_shoulder_press","Machine shoulder press","Machine_Shoulder_Military_Press",5,0,0),
 ("smith_shoulder_press","Smith machine shoulder press","Smith_Machine_Overhead_Shoulder_Press",2.5,0,0),
 ("shrug_machine","Shrug machine","Leverage_Shrug",5,0,0),
 ("smith_upright_row","Smith machine upright row","Smith_Machine_Upright_Row",2.5,0,0),
 # Machines: arms
 ("machine_curl","Machine biceps curl","Machine_Bicep_Curl",2.5,0,0),
 ("machine_preacher_curl","Machine preacher curl","Machine_Preacher_Curls",2.5,0,0),
 ("machine_triceps_extension","Machine triceps extension","Machine_Triceps_Extension",2.5,0,0),
 ("smith_close_grip_bench","Smith machine close-grip press","Smith_Machine_Close-Grip_Bench_Press",2.5,0,0),
 # Machines: legs
 ("pendulum_squat","Pendulum squat",None,5,0,0),
 ("belt_squat","Belt squat",None,5,0,0),
 ("v_squat","V-squat machine",None,5,0,0),
 ("seated_leg_press","Seated leg press",None,5,0,0),
 ("smith_squat","Smith machine squat","Smith_Machine_Squat",2.5,0,0),
 ("smith_split_squat","Smith machine split squat","Smith_Single-Leg_Split_Squat",2.5,0,1),
 ("single_leg_extension","Single-leg extension","Single-Leg_Leg_Extension",2.5,0,1),
 ("standing_leg_curl","Standing single-leg curl","Standing_Leg_Curl",2.5,0,1),
 ("glute_ham_raise","Glute-ham raise","Glute_Ham_Raise",2.5,1,0),
 ("hip_abduction","Hip abduction machine","Thigh_Abductor",5,0,0),
 ("hip_adduction","Hip adduction machine","Thigh_Adductor",5,0,0),
 ("hip_thrust_machine","Hip thrust machine",None,5,0,0),
 ("glute_kickback_machine","Glute kickback machine",None,5,0,1),
 ("smith_rdl","Smith machine Romanian deadlift","Smith_Machine_Stiff-Legged_Deadlift",2.5,0,0),
 ("leg_press_calf_raise","Leg press calf raise","Calf_Press_On_The_Leg_Press_Machine",5,0,0),
 ("calf_press_machine","Calf press machine","Calf_Press",5,0,0),
 ("smith_calf_raise","Smith machine calf raise","Smith_Machine_Calf_Raise",2.5,0,0),
 ("donkey_calf_raise","Donkey calf raise","Donkey_Calf_Raises",5,0,0),
 # Machines: core
 ("ab_crunch_machine","Ab crunch machine","Ab_Crunch_Machine",5,0,0),
 ("rotary_torso","Rotary torso machine",None,5,0,0),
 ("captains_chair","Captain's chair knee raise","Knee_Hip_Raise_On_Parallel_Bars",2.5,1,0),
 # Cables
 ("cable_crossover","Cable crossover (high to low)","Cable_Crossover",2.5,0,0),
 ("low_cable_fly","Low-to-high cable fly","Low_Cable_Crossover",2.5,0,0),
 ("incline_cable_fly","Incline cable fly","Incline_Cable_Flye",2.5,0,0),
 ("single_arm_cable_fly","Single-arm cable fly","Single-Arm_Cable_Crossover",2.5,0,1),
 ("cable_chest_press","Standing cable chest press","Standing_Cable_Chest_Press",2.5,0,0),
 ("close_grip_pulldown","Close-grip lat pulldown","Close-Grip_Front_Lat_Pulldown",2.5,0,0),
 ("v_bar_pulldown","V-bar pulldown","V-Bar_Pulldown",2.5,0,0),
 ("underhand_pulldown","Underhand pulldown","Underhand_Cable_Pulldowns",2.5,0,0),
 ("single_arm_pulldown","Single-arm lat pulldown","One_Arm_Lat_Pulldown",2.5,0,1),
 ("straight_arm_pulldown","Straight-arm pulldown","Straight-Arm_Pulldown",2.5,0,0),
 ("single_arm_cable_row","Single-arm seated cable row","Seated_One-arm_Cable_Pulley_Rows",2.5,0,1),
 ("kneeling_high_row","Kneeling high cable row","Kneeling_High_Pulley_Row",2.5,0,0),
 ("face_pull","Face pull","Face_Pull",2.5,0,0),
 ("cable_rear_delt_fly","Cable rear delt fly","Cable_Rear_Delt_Fly",2.5,0,0),
 ("cable_front_raise","Cable front raise","Front_Cable_Raise",2.5,0,0),
 ("single_arm_cable_lateral","Single-arm cable lateral raise","Standing_Low-Pulley_Deltoid_Raise",1.25,0,1),
 ("cable_upright_row","Cable upright row","Upright_Cable_Row",2.5,0,0),
 ("cable_shoulder_press","Seated cable shoulder press","Seated_Cable_Shoulder_Press",2.5,0,0),
 ("cable_external_rotation","Cable external rotation","External_Rotation_with_Cable",1.25,0,1),
 ("cable_shrug","Cable shrug","Cable_Shrugs",2.5,0,0),
 ("cable_curl","Cable curl","Standing_Biceps_Cable_Curl",2.5,0,0),
 ("rope_hammer_curl","Rope hammer curl","Cable_Hammer_Curls_-_Rope_Attachment",2.5,0,0),
 ("cable_preacher_curl","Cable preacher curl","Cable_Preacher_Curl",2.5,0,0),
 ("high_cable_curl","High cable curl","High_Cable_Curls",2.5,0,0),
 ("single_arm_cable_curl","Single-arm cable curl","Standing_One-Arm_Cable_Curl",1.25,0,1),
 ("reverse_cable_curl","Reverse-grip cable curl","Reverse_Cable_Curl",2.5,0,0),
 ("rope_pushdown","Rope triceps pushdown","Triceps_Pushdown_-_Rope_Attachment",2.5,0,0),
 ("v_bar_pushdown","V-bar triceps pushdown","Triceps_Pushdown_-_V-Bar_Attachment",2.5,0,0),
 ("reverse_grip_pushdown","Reverse-grip pushdown","Reverse_Grip_Triceps_Pushdown",2.5,0,0),
 ("single_arm_pushdown","Single-arm cable triceps extension","Cable_One_Arm_Tricep_Extension",1.25,0,1),
 ("cable_glute_kickback","Cable glute kickback","One-Legged_Cable_Kickback",2.5,0,1),
 ("cable_pull_through","Cable pull-through","Pull_Through",2.5,0,0),
 ("cable_hip_adduction","Cable hip adduction","Cable_Hip_Adduction",2.5,0,1),
 ("cable_woodchop","Cable woodchop","Standing_Cable_Wood_Chop",2.5,0,1),
 ("pallof_press","Pallof press","Pallof_Press",2.5,0,1),
 # Free weights and bodyweight
 ("deadlift","Barbell deadlift","Barbell_Deadlift",5,0,0),
 ("sumo_deadlift","Sumo deadlift","Sumo_Deadlift",5,0,0),
 ("trap_bar_deadlift","Trap bar deadlift","Trap_Bar_Deadlift",5,0,0),
 ("overhead_press","Barbell overhead press","Standing_Military_Press",2.5,0,0),
 ("barbell_row","Barbell row","Bent_Over_Barbell_Row",2.5,0,0),
 ("db_row","One-arm dumbbell row","One-Arm_Dumbbell_Row",2,0,1),
 ("chest_supported_db_row","Chest-supported dumbbell row","Dumbbell_Incline_Row",2,0,0),
 ("db_bench","Dumbbell bench press","Dumbbell_Bench_Press",2,0,0),
 ("incline_bench","Incline barbell bench press","Barbell_Incline_Bench_Press_-_Medium_Grip",2.5,0,0),
 ("decline_bench","Decline barbell bench press","Decline_Barbell_Bench_Press",2.5,0,0),
 ("db_fly","Dumbbell fly","Dumbbell_Flyes",2,0,0),
 ("incline_db_fly","Incline dumbbell fly","Incline_Dumbbell_Flyes",2,0,0),
 ("db_pullover","Dumbbell pullover","Bent-Arm_Dumbbell_Pullover",2,0,0),
 ("dips","Dips","Dips_-_Chest_Version",2.5,1,0),
 ("push_up","Push-up","Pushups",2.5,1,0),
 ("chin_up","Chin-up","Chin-Up",2.5,1,0),
 ("inverted_row","Inverted row","Inverted_Row",2.5,1,0),
 ("arnold_press","Arnold press","Arnold_Dumbbell_Press",2,0,0),
 ("db_lateral_raise","Dumbbell lateral raise","Side_Lateral_Raise",1,0,0),
 ("db_front_raise","Dumbbell front raise","Front_Dumbbell_Raise",1,0,0),
 ("db_rear_delt_fly","Dumbbell rear delt fly","Seated_Bent-Over_Rear_Delt_Raise",1,0,0),
 ("barbell_shrug","Barbell shrug","Barbell_Shrug",5,0,0),
 ("db_shrug","Dumbbell shrug","Dumbbell_Shrug",2,0,0),
 ("barbell_curl","Barbell curl","Barbell_Curl",2.5,0,0),
 ("db_curl","Dumbbell curl","Dumbbell_Bicep_Curl",2,0,0),
 ("hammer_curl","Hammer curl","Hammer_Curls",2,0,0),
 ("preacher_curl","EZ-bar preacher curl","Preacher_Curl",2.5,0,0),
 ("concentration_curl","Concentration curl","Concentration_Curls",1,0,1),
 ("spider_curl","Spider curl","Spider_Curl",2,0,0),
 ("skull_crusher","EZ-bar skull crusher","EZ-Bar_Skullcrusher",2.5,0,0),
 ("close_grip_bench","Close-grip bench press","Close-Grip_Barbell_Bench_Press",2.5,0,0),
 ("db_overhead_triceps","Dumbbell overhead triceps extension","Standing_Dumbbell_Triceps_Extension",2,0,0),
 ("db_kickback","Dumbbell triceps kickback","Tricep_Dumbbell_Kickback",1,0,1),
 ("goblet_squat","Goblet squat","Goblet_Squat",2,0,0),
 ("db_lunge","Dumbbell lunge","Dumbbell_Lunges",2,0,1),
 ("walking_lunge","Barbell walking lunge","Barbell_Walking_Lunge",2.5,0,1),
 ("step_up","Dumbbell step-up","Dumbbell_Step_Ups",2,0,1),
 ("db_rdl","Dumbbell Romanian deadlift","Stiff-Legged_Dumbbell_Deadlift",2,0,0),
 ("good_morning","Good morning","Good_Morning",2.5,0,0),
 ("glute_bridge","Barbell glute bridge","Barbell_Glute_Bridge",5,0,0),
 ("sissy_squat","Sissy squat","Weighted_Sissy_Squat",2.5,1,0),
 ("wrist_curl","Barbell wrist curl","Palms-Up_Barbell_Wrist_Curl_Over_A_Bench",2.5,0,0),
 ("farmers_walk","Farmer's walk","Farmers_Walk",2,0,0),
 ("kb_swing","One-arm kettlebell swing","One-Arm_Kettlebell_Swings",4,0,1),
 ("ab_wheel","Ab wheel rollout","Ab_Roller",2.5,1,0),
 ("decline_crunch","Decline crunch","Decline_Crunch",2.5,1,0),
 ("russian_twist","Russian twist","Russian_Twist",2,1,0),
 # Home-gym gaps for the quiz's dumbbells-only preset
 ("nordic_curl","Nordic curl","Natural_Glute_Ham_Raise",2.5,1,0),
 ("db_calf_raise","Standing dumbbell calf raise","Standing_Dumbbell_Calf_Raise",2,0,0),
 # At home, no equipment (a chair or sofa at most)
 ("bw_squat","Bodyweight squat","Bodyweight_Squat",2.5,1,0),
 ("jump_squat","Jump squat","Freehand_Jump_Squat",2.5,1,0),
 ("bw_lunge","Bodyweight lunge","Bodyweight_Walking_Lunge",2.5,1,1),
 ("bw_step_up","Chair step-up","Step-up_with_Knee_Raise",2.5,1,1),
 ("bw_glute_bridge","Bodyweight glute bridge","Butt_Lift_Bridge",2.5,1,0),
 ("single_leg_glute_bridge","Single-leg glute bridge","Single_Leg_Glute_Bridge",2.5,1,1),
 ("bw_glute_kickback","Kneeling glute kickback","Glute_Kickback",2.5,1,1),
 ("bw_calf_raise","Bodyweight calf raise",None,2.5,1,0),
 ("incline_push_up","Incline push-up","Incline_Push-Up",2.5,1,0),
 ("decline_push_up","Feet-elevated push-up","Push-Ups_With_Feet_Elevated",2.5,1,0),
 ("close_push_up","Close-grip push-up","Push-Ups_-_Close_Triceps_Position",2.5,1,0),
 ("chair_dips","Chair dips","Bench_Dips",2.5,1,0),
 ("superman","Superman","Superman",2.5,1,0),
 ("reverse_crunch","Reverse crunch","Reverse_Crunch",2.5,1,0),
 ("bicycle_crunch","Bicycle crunch","Air_Bike",2.5,1,0),
 ("dead_bug","Dead bug","Dead_Bug",2.5,1,0),
]
# The dataset tags a few of these with an odd main muscle.
MUSCLE_FIX = {"Cable_Hip_Adduction": ["adductors"], "Trap_Bar_Deadlift": ["glutes", "quadriceps"]}
# Exercises free-exercise-db doesn't have: our own text, photos borrowed from the closest movement.
CUSTOM = {
    "machine_lateral_raise": {
        "primaryMuscles": ["shoulders"], "secondaryMuscles": [], "equipment": "machine", "category": "strength",
        "instructions": [
            "Set the seat so your shoulders line up with the machine's pivot, and rest the pads against the outside of your arms just above the elbows.",
            "Hold the handles lightly, sit tall with your chest against the pad if there is one, and keep a slight bend in your elbows.",
            "Raise your arms out to the sides by pushing through the pads until your upper arms are about level with your shoulders.",
            "Pause briefly at the top, then lower under control until the weight stack nearly touches. Don't shrug or swing.",
        ],
        # Same movement as the dumbbell version; photos show the dumbbell form.
        "images": data["Side_Lateral_Raise"]["images"],
    },
}

def machine(primary, secondary, photos_from, *steps):
    return {"primaryMuscles": primary, "secondaryMuscles": secondary, "equipment": "machine", "category": "strength",
            "instructions": list(steps), "images": data[photos_from]["images"]}
# Photos for these come from the closest movement in the dataset.
CUSTOM.update({
    "low_row_machine": machine(["middle back"], ["lats", "biceps"], "Leverage_Iso_Row",
        "Sit with your chest against the pad and feet braced, and take the low handles with a neutral grip.",
        "Pull the handles toward your lower ribs, driving your elbows back close to your sides and squeezing your shoulder blades together.",
        "Pause, then let your arms straighten under control until you feel a stretch across your upper back."),
    "machine_lat_pulldown": machine(["lats"], ["biceps", "middle back"], "Wide-Grip_Lat_Pulldown",
        "Set the thigh pad so your legs are locked in, then take both handles with your arms fully stretched overhead.",
        "Pull the handles down and slightly back toward your upper chest, leading with your elbows. You can work one arm at a time.",
        "Squeeze your lats at the bottom, then let the handles rise slowly until your arms are straight again."),
    "pullover_machine": machine(["lats"], ["chest", "triceps"], "Bent-Arm_Dumbbell_Pullover",
        "Set the seat so your shoulders line up with the machine's pivot, and rest the backs of your upper arms on the pads.",
        "Starting with your arms high behind your head, push the pads down in an arc toward your hips using your lats, not your hands.",
        "Pause at the bottom, then let the pads return slowly to a full stretch overhead."),
    "back_extension_machine": machine(["lower back"], ["glutes", "hamstrings"], "Hyperextensions_Back_Extensions",
        "Sit with the pad across your upper back, feet on the platform and the belt or thigh pad snug.",
        "Extend your back by pushing the pad backward until your torso is roughly upright or slightly past it. Keep your neck neutral.",
        "Return forward slowly to the start. Don't let the stack slam or bounce."),
    "pendulum_squat": machine(["quadriceps"], ["glutes"], "Hack_Squat",
        "Step in with your back against the pad and shoulders under the pads, feet about shoulder-width and slightly forward on the platform.",
        "Release the safety and squat down as the sled swings back, letting your knees travel forward until your thighs are at least parallel.",
        "Drive through your whole foot to stand back up, stopping just short of locking your knees."),
    "belt_squat": machine(["quadriceps"], ["glutes", "adductors"], "Weighted_Squat",
        "Attach the belt around your hips, stand on the platform with feet shoulder-width and hold the handles for balance.",
        "Release the lever, then squat straight down with your chest up until your thighs are about parallel or lower.",
        "Push through your feet to stand up. Your back carries no load, so focus on the legs."),
    "v_squat": machine(["quadriceps"], ["glutes", "hamstrings"], "Hack_Squat",
        "Stand on the platform facing the machine with the pads on your shoulders and feet about hip-width.",
        "Release the safety and sit back and down until your thighs are about parallel to the platform.",
        "Drive back up through your heels and mid-foot, keeping your back against the pad."),
    "seated_leg_press": machine(["quadriceps"], ["glutes", "hamstrings"], "Leg_Press",
        "Adjust the seat so your knees are bent about 90 degrees with your feet flat on the plate, shoulder-width apart.",
        "Press the plate away by straightening your legs, stopping just short of locking your knees.",
        "Let the plate come back under control until your knees reach about 90 degrees, without your lower back lifting off the pad."),
    "hip_thrust_machine": machine(["glutes"], ["hamstrings"], "Barbell_Hip_Thrust",
        "Sit with your upper back against the pad, the belt or pad across your hips and your feet flat about hip-width.",
        "Drive your hips up by squeezing your glutes until your body is straight from shoulders to knees. Keep your chin tucked.",
        "Hold for a second at the top, then lower your hips under control."),
    "glute_kickback_machine": machine(["glutes"], ["hamstrings"], "One-Legged_Cable_Kickback",
        "Set up on the machine with your chest or forearms on the pad and one foot on the platform or behind the roller.",
        "Push your working leg back and up by squeezing your glute, without arching your lower back.",
        "Pause at the top, return slowly, and finish all reps before switching legs."),
    "rotary_torso": machine(["abdominals"], [], "Standing_Cable_Wood_Chop",
        "Sit or kneel on the machine with your chest against the pad and lock your legs in place.",
        "Rotate your torso to one side against the resistance using your obliques, keeping your hips still.",
        "Return slowly to the middle. Do all reps to one side, then set the machine for the other side."),
})
CUSTOM["bw_calf_raise"] = dict(machine(["calves"], [], "Standing_Dumbbell_Calf_Raise",
    "Stand with the balls of your feet on a step or the floor, and rest a hand on a wall for balance.",
    "Rise onto your toes as high as you can and pause for a second at the top.",
    "Lower slowly until your heels are below the step, or touch the floor. Do one leg at a time once it gets easy."), equipment="body only")
exercises = []
for key, name, did, inc, bw, uni in EX:
    src = data[did] if did else CUSTOM[key]
    exercises.append({"key": key, "name": name, "datasetId": did,
        "primaryMuscles": MUSCLE_FIX.get(did, src["primaryMuscles"]), "secondaryMuscles": src["secondaryMuscles"],
        "equipment": src.get("equipment") or "other", "category": src.get("category") or "strength",
        "instructions": src["instructions"], "images": src["images"],
        "incrementKg": inc, "isBodyweight": bool(bw), "isUnilateral": bool(uni)})

# replaces: the exercise this slot held in an earlier seed; existing installs swap it in once (SeedLoader.upgradeBuiltinPlan).
def ex(key, sets, reps, rir, alts=(), superset=None, note=None, replaces=None):
    lo, hi = reps; rl, rh = rir
    e = {"exercise": key, "sets": sets, "repMin": lo, "repMax": hi, "rirMin": rl, "rirMax": rh,
         "alternatives": list(alts), "superset": superset, "note": note}
    if replaces: e["replaces"] = replaces
    return e
days = [
 ("Upper A", 1, [ex("bench",4,(5,8),(2,2)), ex("chest_supported_row",4,(6,10),(1,2), note="Machine or T-bar"),
   ex("incline_db_press",3,(8,12),(1,2)), ex("lat_pulldown",3,(8,12),(1,1), note="Wide or neutral grip"),
   ex("single_arm_cable_lateral",3,(12,20),(0,1), alts=["cable_lateral_raise"], note="Reps per arm. Cable from behind, start with the arm across your body", replaces="cable_lateral_raise"), ex("overhead_cable_triceps",3,(10,15),(0,1)), ex("incline_db_curl",3,(10,15),(0,1))]),
 ("Lower A", 2, [ex("back_squat",4,(5,8),(2,2)), ex("rdl",3,(6,10),(2,2)), ex("leg_press",3,(10,15),(1,1)),
   ex("seated_leg_curl",3,(10,15),(0,1)), ex("standing_calf_raise",4,(10,15),(0,1), note="2 s pause at the bottom"),
   ex("cable_crunch",3,(10,15),(1,1))]),
 ("Upper B", 4, [ex("db_shoulder_press",3,(6,10),(2,2)), ex("pull_up",3,(6,10),(1,2), note="Weighted once 10+ is easy, or assisted"),
   ex("machine_chest_press",3,(8,12),(0,1)), ex("seated_cable_row",3,(10,12),(1,1)),
   ex("pec_deck",2,(12,15),(0,0), alts=["cable_fly"]), ex("machine_lateral_raise",3,(12,20),(0,0)),
   ex("reverse_pec_deck",2,(15,20),(0,0), note="Rear delts"), ex("machine_preacher_curl",3,(8,12),(0,1), alts=["preacher_curl", "ez_curl"], superset="A", note="Let the arms go almost straight at the bottom", replaces="ez_curl"),
   ex("triceps_pushdown",3,(8,12),(0,1), superset="A")]),
 ("Lower B", 5, [ex("hack_squat",3,(6,10),(2,2), alts=["front_squat"]), ex("hip_thrust",3,(8,12),(1,2)),
   ex("bulgarian_split_squat",3,(8,12),(1,2), note="Reps per leg"), ex("seated_leg_curl",3,(10,15),(0,1), alts=["lying_leg_curl"], note="Lean forward a little for a deeper stretch", replaces="lying_leg_curl"),
   ex("leg_extension",3,(12,15),(0,0)), ex("leg_press_calf_raise",3,(12,20),(0,0), alts=["seated_calf_raise"], note="Knees straight, 2 s pause at the bottom", replaces="seated_calf_raise"), ex("hanging_leg_raise",3,(10,15),(1,1))]),
]
plan = {"key": "upper_lower_12", "name": "Upper/Lower 12-week", "weeks": 12,
  "warmup": "5 min bike or incline walk, then ramp-up sets on the first lift: 50% x 8, 70% x 5, 85% x 3.",
  "days": [{"name": n, "weekday": wd, "exercises": [dict(e, restMinSec=120 if i < 2 else 90, restMaxSec=180 if i < 2 else 120)
            for i, e in enumerate(es)]} for n, wd, es in days],
  "weekRules": [
    {"weekFrom":1,"weekTo":2,"type":"learn","setFactor":1.0,"rirOverride":None,"message":"Stop at 2–3 RIR and find your working weights."},
    {"weekFrom":3,"weekTo":6,"type":"normal","setFactor":1.0,"rirOverride":None,"message":None},
    {"weekFrom":7,"weekTo":7,"type":"deload","setFactor":0.5,"rirOverride":"3–4","message":"Deload: half the sets, same weights."},
    {"weekFrom":8,"weekTo":11,"type":"addVolume","setFactor":1.0,"rirOverride":None,"message":"Add 1 set to 2–3 lagging muscles?"},
    {"weekFrom":12,"weekTo":12,"type":"deload","setFactor":0.5,"rirOverride":"3–4","message":"Deload and review the block."},
  ]}
# Ready-made workouts to start any day, outside the weekly plan (SeedLoader.seedWorkouts). Users can edit or delete them.
def wk(key, sets, reps, rest, note=None):
    return dict(ex(key, sets, reps, (1, 2), note=note), restMinSec=rest[0], restMaxSec=rest[1])
workouts = [
 {"key": "home_full", "name": "Home: full body", "exercises": [
   wk("bw_squat",3,(15,25),(60,90)), wk("push_up",3,(8,20),(60,90), note="Too hard? Swap to incline push-ups on a sofa or table"),
   wk("bw_lunge",3,(10,15),(60,90), note="Reps per leg"), wk("superman",3,(12,20),(45,60), note="Hold 2 s at the top"),
   wk("single_leg_glute_bridge",3,(10,15),(45,60), note="Reps per leg"), wk("dead_bug",3,(10,16),(45,60))]},
 {"key": "home_upper", "name": "Home: upper body and core", "exercises": [
   wk("push_up",3,(8,20),(60,90)), wk("chair_dips",3,(8,15),(60,90), note="Use a sturdy chair against a wall"),
   wk("decline_push_up",3,(6,15),(60,90), note="Feet on a chair or sofa"), wk("superman",3,(12,20),(45,60), note="Hold 2 s at the top"),
   wk("close_push_up",2,(6,15),(60,90)), wk("reverse_crunch",3,(10,20),(45,60)), wk("bicycle_crunch",3,(16,30),(45,60))]},
 {"key": "home_legs", "name": "Home: legs and glutes", "exercises": [
   wk("jump_squat",3,(8,12),(60,90)), wk("bw_lunge",3,(10,20),(60,90), note="Reps per leg"),
   wk("bw_step_up",3,(10,15),(60,90), note="Reps per leg, on a sturdy chair or step"), wk("single_leg_glute_bridge",3,(10,20),(45,60), note="Reps per leg"),
   wk("bw_glute_kickback",3,(12,20),(45,60), note="Reps per leg"), wk("bw_calf_raise",3,(15,30),(45,60))]},
 {"key": "gym_full", "name": "Gym: full body", "exercises": [
   wk("leg_press",3,(8,12),(120,180)), wk("machine_chest_press",3,(8,12),(120,180)), wk("seated_cable_row",3,(8,12),(90,120)),
   wk("rdl",3,(8,10),(120,180)), wk("db_shoulder_press",2,(8,12),(90,120)), wk("lat_pulldown",2,(8,12),(90,120)), wk("cable_crunch",3,(10,15),(60,90))]},
]
json.dump({"exercises": exercises, "plan": plan, "workouts": workouts}, open(sys.argv[2], "w"), indent=1, ensure_ascii=False)

# ---- Templates for the onboarding quiz (seed/templates.json, next to program.json).
# A slot names a movement pattern; the app fills it with the first candidate the person's equipment
# and injuries allow (core/PlanBuilder.kt). Volume per muscle is counted from the pattern's muscle map.
PATTERNS = {
 "squat": ({"quads": 1, "glutes": 0.5}, None, "back_squat hack_squat leg_press pendulum_squat smith_squat belt_squat goblet_squat"),
 "hinge": ({"hamstrings": 1, "glutes": 1, "lower_back": 0.5}, None, "rdl db_rdl smith_rdl cable_pull_through back_extension"),
 "horizontal_press": ({"chest": 1, "triceps": 0.5, "front_delts": 0.5}, None, "bench db_bench machine_chest_press smith_bench push_up"),
 "incline_press": ({"chest": 1, "front_delts": 0.5, "triceps": 0.5}, "horizontal_press", "incline_db_press incline_machine_press smith_incline_bench incline_bench"),
 "vertical_press": ({"front_delts": 1, "side_delts": 0.5, "triceps": 0.5}, None, "db_shoulder_press machine_shoulder_press overhead_press smith_shoulder_press cable_shoulder_press"),
 "horizontal_pull": ({"back": 1, "biceps": 0.5, "rear_delts": 0.5}, None, "chest_supported_row seated_cable_row machine_row chest_supported_db_row db_row inverted_row"),
 "vertical_pull": ({"back": 1, "biceps": 0.5}, None, "lat_pulldown pull_up machine_lat_pulldown close_grip_pulldown chin_up db_pullover"),
 "single_leg": ({"quads": 1, "glutes": 1}, "squat", "bulgarian_split_squat smith_split_squat db_lunge step_up"),
 "knee_flexion": ({"hamstrings": 1}, "hinge", "seated_leg_curl lying_leg_curl standing_leg_curl glute_ham_raise nordic_curl"),
 "knee_extension": ({"quads": 1}, None, "leg_extension single_leg_extension sissy_squat"),
 "hip_extension": ({"glutes": 1, "hamstrings": 0.5}, "hinge", "hip_thrust hip_thrust_machine glute_bridge"),
 "calf": ({"calves": 1}, None, "standing_calf_raise leg_press_calf_raise seated_calf_raise smith_calf_raise calf_press_machine db_calf_raise"),
 "lateral_raise": ({"side_delts": 1}, None, "single_arm_cable_lateral machine_lateral_raise cable_lateral_raise db_lateral_raise"),
 "rear_delt": ({"rear_delts": 1}, None, "reverse_pec_deck face_pull cable_rear_delt_fly db_rear_delt_fly"),
 "fly": ({"chest": 1}, "horizontal_press", "pec_deck cable_fly db_fly low_cable_fly"),
 "biceps": ({"biceps": 1}, None, "incline_db_curl cable_curl ez_curl db_curl machine_preacher_curl hammer_curl"),
 "triceps": ({"triceps": 1}, None, "overhead_cable_triceps triceps_pushdown rope_pushdown skull_crusher db_overhead_triceps machine_triceps_extension"),
 "core": ({"abs": 1}, None, "cable_crunch hanging_leg_raise ab_crunch_machine captains_chair decline_crunch"),
}
# Equipment items match the quiz checklist: barbell rack bench dumbbells ez_bar cable machines smith pullup_bar dip_station kettlebell
EQUIP_DEFAULT = {"machine": ["machines"], "cable": ["cable"], "dumbbell": ["dumbbells"], "barbell": ["barbell"],
                 "e-z curl bar": ["ez_bar"], "kettlebells": ["kettlebell"], "body only": [], "other": []}
NEEDS = {
 "bench": ["barbell", "rack", "bench"], "incline_bench": ["barbell", "rack", "bench"],
 "back_squat": ["barbell", "rack"], "front_squat": ["barbell", "rack"], "overhead_press": ["barbell", "rack"],
 "inverted_row": ["barbell", "rack"], "hip_thrust": ["barbell", "bench"], "glute_bridge": ["barbell"],
 "db_bench": ["dumbbells", "bench"], "incline_db_press": ["dumbbells", "bench"], "db_shoulder_press": ["dumbbells", "bench"],
 "chest_supported_db_row": ["dumbbells", "bench"], "db_row": ["dumbbells", "bench"], "db_fly": ["dumbbells", "bench"],
 "db_pullover": ["dumbbells", "bench"], "incline_db_curl": ["dumbbells", "bench"], "bulgarian_split_squat": ["dumbbells", "bench"],
 "step_up": ["dumbbells", "bench"], "db_rear_delt_fly": ["dumbbells", "bench"],
 "pull_up": ["pullup_bar"], "chin_up": ["pullup_bar"], "hanging_leg_raise": ["pullup_bar"], "dips": ["dip_station"],
 "captains_chair": ["machines"], "back_extension": ["machines"], "glute_ham_raise": ["machines"],
 "skull_crusher": ["ez_bar", "bench"], "decline_crunch": ["bench"], "goblet_squat": ["dumbbells"], "sissy_squat": [],
 "preacher_curl": ["ez_bar", "bench"], "front_squat": ["barbell", "rack"],
}
AVOID = {
 "shoulder": "bench incline_bench smith_bench smith_incline_bench dips overhead_press db_shoulder_press machine_shoulder_press smith_shoulder_press cable_shoulder_press db_fly db_pullover",
 "elbow": "skull_crusher overhead_cable_triceps db_overhead_triceps",
 "wrist": "push_up barbell_curl front_squat skull_crusher",
 "lower_back": "back_squat front_squat rdl db_rdl smith_rdl good_morning barbell_row t_bar_row back_extension",
 "knee": "back_squat front_squat hack_squat pendulum_squat smith_squat sissy_squat leg_extension single_leg_extension bulgarian_split_squat smith_split_squat db_lunge step_up nordic_curl",
 "hip": "bulgarian_split_squat smith_split_squat db_lunge step_up",
}
TECHNICAL = set("back_squat front_squat rdl overhead_press barbell_row".split())
by_key = {e["key"]: e for e in exercises}
for pat, (_, _, cands) in PATTERNS.items():
    for k in cands.split(): assert k in by_key, k + " is not in the library"
tags = {}
for k, e in by_key.items():
        tags[k] = {"needs": NEEDS[k] if k in NEEDS else ["smith"] if k.startswith("smith_") else EQUIP_DEFAULT[e["equipment"]],
                   "avoidIf": sorted(j for j, ks in AVOID.items() if k in ks.split()), "technical": k in TECHNICAL}
for k in [x["exercise"] for d in plan["days"] for x in d["exercises"]]:
    assert k in tags, k + " (in the built-in plan) needs a pattern"

# Default reps, RIR and rest per slot role; [repMin, repMax, rirMin, rirMax].
ROLES = {
 "main": {"beginner": [8, 12, 2, 3], "intermediate": [5, 8, 2, 2], "rest": [120, 180]},
 "compound": {"beginner": [8, 12, 2, 2], "intermediate": [8, 12, 1, 2], "rest": [120, 180]},
 "isolation": {"beginner": [10, 15, 1, 2], "intermediate": [10, 15, 0, 1], "rest": [90, 120]},
 "small": {"beginner": [12, 20, 1, 2], "intermediate": [12, 20, 0, 1], "rest": [60, 90]},
}
BLOCKS = {
 8: [{"weekFrom": 1, "weekTo": 2, "type": "learn", "setFactor": 1.0, "rirOverride": None, "message": "Stop at 2–3 RIR and find your working weights."},
     {"weekFrom": 3, "weekTo": 7, "type": "normal", "setFactor": 1.0, "rirOverride": None, "message": None},
     {"weekFrom": 8, "weekTo": 8, "type": "deload", "setFactor": 0.5, "rirOverride": "3–4", "message": "Deload: half the sets, same weights."}],
 12: plan["weekRules"],
}
SMALL = {"lateral_raise", "rear_delt", "calf", "core"}
def slot(spec, main=False):
    pat, sets = spec.split(":")[:2]
    prefer = spec.split(":")[2] if spec.count(":") == 2 else None
    role = "main" if main else "small" if pat in SMALL else "isolation" if pat in {"knee_flexion", "knee_extension", "fly", "biceps", "triceps"} else "compound"
    return {"pattern": pat, "role": role, "sets": int(sets), **({"prefer": prefer} if prefer else {})}
def day(name, specs):
    s = specs.split()
    return {"name": name, "slots": [slot(x, main=(i == 0)) for i, x in enumerate(s)]}
PATTERN_OF = {k: p for p, (_, _, c) in PATTERNS.items() for k in c.split()}
# JOHNNY's plan as slots: same exercises, sets, reps, RIR, rest, supersets and notes.
ul4_i_days = [{"name": d["name"], "slots": [{"pattern": PATTERN_OF[x["exercise"]], "role": "main" if i == 0 else "compound",
    "sets": x["sets"], "prefer": x["exercise"], "reps": [x["repMin"], x["repMax"]], "rir": [x["rirMin"], x["rirMax"]],
    "rest": [x["restMinSec"], x["restMaxSec"]], "superset": x["superset"], "note": x["note"], "alts": x["alternatives"]}
    for i, x in enumerate(d["exercises"])]} for d in plan["days"]]
warm = "5 min bike or brisk walk, then 2–3 lighter ramp-up sets on the first lift."
T = lambda key, name, level, weeks, days: {"key": key, "version": 1, "name": name, "level": level, "weeks": weeks, "warmup": warm, "days": days}
TEMPLATES = [
 T("fb2", "Full body 2-day", "both", 8, [
   day("Full body A", "squat:3:leg_press horizontal_press:3:machine_chest_press horizontal_pull:3:seated_cable_row knee_flexion:2 lateral_raise:2 biceps:2"),
   day("Full body B", "hinge:3 vertical_pull:3 incline_press:3 knee_extension:2 lateral_raise:2 triceps:2")]),
 T("fb3_b", "Full body 3-day", "beginner", 8, [
   day("Full body A", "squat:3 horizontal_press:3 horizontal_pull:3 knee_flexion:2 lateral_raise:2 core:2"),
   day("Full body B", "hinge:3 vertical_pull:3 incline_press:3 knee_flexion:3 biceps:2 triceps:2"),
   day("Full body C", "squat:3:leg_press horizontal_press:2:machine_chest_press vertical_pull:3 knee_extension:2 lateral_raise:2 calf:3")]),
 T("fb3_i", "Full body 3-day", "intermediate", 12, [
   day("Full body A", "squat:4 horizontal_press:4 horizontal_pull:3 knee_flexion:3 lateral_raise:3 triceps:2"),
   day("Full body B", "hinge:4 vertical_pull:4 incline_press:3 knee_extension:3 lateral_raise:3 biceps:3"),
   day("Full body C", "single_leg:4 horizontal_press:3:machine_chest_press horizontal_pull:3:seated_cable_row knee_flexion:3 rear_delt:2 calf:3 biceps:2 triceps:2")]),
 T("ul4_b", "Upper/Lower 4-day", "beginner", 8, [
   day("Upper A", "horizontal_press:3 horizontal_pull:3 vertical_press:2 vertical_pull:3 lateral_raise:2 biceps:2"),
   day("Lower A", "squat:3 hinge:3 knee_flexion:2 knee_extension:2 calf:3 core:2"),
   day("Upper B", "incline_press:3 vertical_pull:3:pull_up horizontal_press:2:machine_chest_press horizontal_pull:3:seated_cable_row lateral_raise:2 triceps:2"),
   day("Lower B", "hinge:3 squat:3:leg_press single_leg:2 knee_flexion:2 calf:3 core:2")]),
 T("ul4_i", "Upper/Lower 4-day", "intermediate", 12, ul4_i_days),
 T("ulppl5", "Upper/Lower + Push/Pull/Legs 5-day", "intermediate", 12, [
   day("Upper", "horizontal_press:3 horizontal_pull:3 vertical_press:2 vertical_pull:3 lateral_raise:3 biceps:2 triceps:2"),
   day("Lower", "squat:3 hinge:3 knee_flexion:3 knee_extension:2 calf:3"),
   day("Push", "incline_press:3 horizontal_press:3:machine_chest_press fly:2 lateral_raise:3 triceps:3"),
   day("Pull", "vertical_pull:3:pull_up horizontal_pull:3:seated_cable_row rear_delt:3 biceps:3 core:2"),
   day("Legs", "squat:3:hack_squat hip_extension:3 single_leg:2 knee_flexion:3 calf:3")]),
 T("ppl6", "Push/Pull/Legs 6-day", "intermediate", 12, [
   day("Push A", "horizontal_press:3 incline_press:3 vertical_press:2 lateral_raise:3 triceps:3"),
   day("Pull A", "vertical_pull:3 horizontal_pull:3 rear_delt:2 biceps:3"),
   day("Legs A", "squat:3 hinge:3 knee_flexion:2 knee_extension:2 calf:3"),
   day("Push B", "incline_press:3:incline_machine_press horizontal_press:3:machine_chest_press vertical_press:2:machine_shoulder_press lateral_raise:3:machine_lateral_raise triceps:3:triceps_pushdown"),
   day("Pull B", "vertical_pull:3:pull_up horizontal_pull:3:seated_cable_row rear_delt:2:face_pull biceps:3:cable_curl"),
   day("Legs B", "squat:3:hack_squat hinge:3:db_rdl knee_flexion:2:lying_leg_curl knee_extension:2 calf:3:leg_press_calf_raise")]),
]
for t in TEMPLATES:
    for d in t["days"]:
        for s_ in d["slots"]:
            assert s_["pattern"] in PATTERNS and s_.get("prefer", s_["pattern"] and None) in (None, *PATTERNS[s_["pattern"]][2].split()), (t["key"], s_)
json.dump({"patterns": {k: {"muscles": m, "fallback": f, "candidates": c.split()} for k, (m, f, c) in PATTERNS.items()},
           "tags": tags, "roles": ROLES, "blocks": {str(k): v for k, v in BLOCKS.items()}, "templates": TEMPLATES},
          open(sys.argv[2].replace("program.json", "templates.json"), "w"), indent=1, ensure_ascii=False)
