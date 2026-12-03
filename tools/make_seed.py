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
exercises = []
for key, name, did, inc, bw, uni in EX:
    src = data[did] if did else CUSTOM[key]
    exercises.append({"key": key, "name": name, "datasetId": did,
        "primaryMuscles": src["primaryMuscles"], "secondaryMuscles": src["secondaryMuscles"],
        "equipment": src.get("equipment") or "other", "category": src.get("category") or "strength",
        "instructions": src["instructions"], "images": src["images"],
        "incrementKg": inc, "isBodyweight": bool(bw), "isUnilateral": bool(uni)})

def ex(key, sets, reps, rir, alts=(), superset=None, note=None):
    lo, hi = reps; rl, rh = rir
    return {"exercise": key, "sets": sets, "repMin": lo, "repMax": hi, "rirMin": rl, "rirMax": rh,
            "alternatives": list(alts), "superset": superset, "note": note}
days = [
 ("Upper A", 1, [ex("bench",4,(5,8),(2,2)), ex("chest_supported_row",4,(6,10),(1,2), note="Machine or T-bar"),
   ex("incline_db_press",3,(8,12),(1,2)), ex("lat_pulldown",3,(8,12),(1,1), note="Wide or neutral grip"),
   ex("cable_lateral_raise",3,(12,20),(0,1)), ex("overhead_cable_triceps",3,(10,15),(0,1)), ex("incline_db_curl",3,(10,15),(0,1))]),
 ("Lower A", 2, [ex("back_squat",4,(5,8),(2,2)), ex("rdl",3,(6,10),(2,2)), ex("leg_press",3,(10,15),(1,1)),
   ex("seated_leg_curl",3,(10,15),(0,1)), ex("standing_calf_raise",4,(10,15),(0,1), note="2 s pause at the bottom"),
   ex("cable_crunch",3,(10,15),(1,1))]),
 ("Upper B", 4, [ex("db_shoulder_press",3,(6,10),(2,2)), ex("pull_up",3,(6,10),(1,2), note="Weighted once 10+ is easy, or assisted"),
   ex("machine_chest_press",3,(8,12),(0,1)), ex("seated_cable_row",3,(10,12),(1,1)),
   ex("pec_deck",2,(12,15),(0,0), alts=["cable_fly"]), ex("machine_lateral_raise",3,(12,20),(0,0)),
   ex("reverse_pec_deck",2,(15,20),(0,0), note="Rear delts"), ex("ez_curl",3,(8,12),(0,1), superset="A"),
   ex("triceps_pushdown",3,(8,12),(0,1), superset="A")]),
 ("Lower B", 5, [ex("hack_squat",3,(6,10),(2,2), alts=["front_squat"]), ex("hip_thrust",3,(8,12),(1,2)),
   ex("bulgarian_split_squat",3,(8,12),(1,2), note="Reps per leg"), ex("lying_leg_curl",3,(10,15),(0,1)),
   ex("leg_extension",3,(12,15),(0,0)), ex("seated_calf_raise",3,(12,20),(0,0)), ex("hanging_leg_raise",3,(10,15),(1,1))]),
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
json.dump({"exercises": exercises, "plan": plan}, open(sys.argv[2], "w"), indent=1, ensure_ascii=False)
