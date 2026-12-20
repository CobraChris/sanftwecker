#!/usr/bin/env python3
"""Synthetic Android emulator visual test, no personal data or production credentials."""
import os
import json
import pathlib
import re
import subprocess
import time
import xml.etree.ElementTree as ET
from PIL import Image, ImageChops

PKG = "com.cobrachris.sanftwecker"
OUT = pathlib.Path("visual-results")
OUT.mkdir(exist_ok=True)

def adb(*args, data=None):
    return subprocess.check_output(["adb", *args], input=data, timeout=60)

def shell(*args):
    return adb("shell", *args)

def launch():
    shell("am", "start", "-W", "-n", PKG + "/.MainActivity")
    time.sleep(2)

def xml():
    shell("uiautomator", "dump", "/sdcard/moss-window.xml")
    return ET.fromstring(adb("exec-out", "cat", "/sdcard/moss-window.xml"))

def find(label):
    for attempt in range(8):
        try:
            root=xml()
            for node in root.iter("node"):
                if label in (node.get("text"),node.get("content-desc")):
                    coords=[int(v) for v in re.findall(r"\d+",node.get("bounds",""))]
                    if len(coords)==4 and coords[2]>coords[0] and coords[3]>coords[1]:
                        return ((coords[0]+coords[2])//2,(coords[1]+coords[3])//2)
        except (ET.ParseError,subprocess.CalledProcessError):
            pass
        time.sleep(1)
    raise RuntimeError("UI control not found: "+label)

def tap(label):
    x,y=find(label)
    shell("input","tap",str(x),str(y))
    time.sleep(1)

def capture(name):
    time.sleep(1)
    path=OUT/(name+".png")
    path.write_bytes(adb("exec-out","screencap","-p"))
    with Image.open(path) as im:
        assert im.width>=720 and im.height>=1200
        thumb=im.convert("RGB")
        thumb.thumbnail((540,1170))
        thumb.save(OUT/(name+".jpg"),quality=86)

def choose(label):
    tap("Weitere Optionen, Sortierung und Einrichtung")
    tap("Erscheinungsbild")
    tap(label)
    find("Aktive Wecker: 0")

def detail(prefix):
    tap("Morgenroutine")
    find("Wecker bearbeiten")
    capture(prefix+"-detail")
    shell("input","keyevent","4")
    find("Aktive Wecker: 0")

def seed():
    prefs=ET.Element("map")
    def put(tag,name,value):
        if tag=="string":
            ET.SubElement(prefs,tag,{"name":name}).text=str(value)
        else:
            ET.SubElement(prefs,tag,{"name":name,"value":str(value)})
    put("boolean","migrated","true")
    put("string","ids","1,2,3,4")
    put("int","next_id",5)
    for i,(name,h,m) in enumerate([("Morgenroutine",7,15),("Wochenende",9,0),("Training",10,30),("Termin",11,45)],1):
        p="alarm_"+str(i)+"_"
        put("string",p+"name",name)
        put("boolean",p+"enabled","false")
        put("int",p+"hour",h)
        put("int",p+"minute",m)
        put("int",p+"days",127)
    shell("am","force-stop",PKG)
    shell("run-as",PKG,"mkdir","-p","shared_prefs")
    adb("shell","-T","run-as "+PKG+" sh -c 'cat > shared_prefs/sanftwecker_settings_v3.xml'",data=ET.tostring(prefs,encoding="utf-8",xml_declaration=True))

def seed_extra():
    def write_pref(name,values):
        root=ET.Element("map")
        for tag,key,value in values:
            if tag=="string":
                ET.SubElement(root,tag,{"name":key}).text=str(value)
            else:
                ET.SubElement(root,tag,{"name":key,"value":str(value)})
        adb("shell","-T","run-as "+PKG+" sh -c 'cat > shared_prefs/"+name+".xml'",data=ET.tostring(root,encoding="utf-8",xml_declaration=True))
    timers=[dict(id=i,name=n,duration=ms,remaining=ms,state=0,favorite=True) for i,(n,ms) in enumerate([("Dehnen",120000),("Übungsdauer",45000),("Training",60000),("Pause",10000)],1)]
    write_pref("sanftwecker_multi_timers_v1",[("string","items",json.dumps(timers)),("int","next_id",5),("boolean","screenshot_timers_20261107_imported","true")])
    write_pref("sanftwecker_stopwatches_v1",[("string","sessions",json.dumps([dict(id=1,name="Trainingszeit",accumulated=27390,running=False,favorite=False,laps=[])])),("int","next_id",2)])
    write_pref("sanftwecker_reminders_v1",[
        ("int","last_id",2),("string","1_title","Pflanzen gießen"),
        ("long","1_due",int(time.time()*1000)+86400000),("boolean","1_done","false"),
        ("int","1_repeat",1),("int","1_postpone",60),
        ("string","2_title","Einkauf erledigt"),("long","2_due",int(time.time()*1000)-86400000),
        ("boolean","2_done","true")])

def other_screens(prefix):
    tap("Erinnerungen öffnen")
    find("Pflanzen gießen")
    find("Bevorstehend")
    find("+ 60 Min.")
    find("▸ Erledigt (1)")
    capture(prefix+"-reminders")
    tap("▸ Erledigt (1)")
    find("Einkauf erledigt")
    capture(prefix+"-reminders-archive")
    tap("Timer öffnen")
    find("Dehnen")
    capture(prefix+"-timers")
    tap("Stoppuhr öffnen")
    find("Meine Stoppuhren")
    find("Trainingszeit")
    capture(prefix+"-stopwatch")
    tap("Weltuhr öffnen")
    find("Stadt zur Weltuhr hinzufügen")
    capture(prefix+"-worldclock")
    tap("Wecker öffnen")
    find("Aktive Wecker: 0")

seed()
seed_extra()
launch()
find("Morgenroutine")
capture("original-home")
detail("original")
other_screens("original")
choose("Moos – natürliche Fototexturen")
capture("moss-home")
detail("moss")
other_screens("moss")
shell("am","force-stop",PKG)
launch()
find("Morgenroutine")
assert b">moss<" in adb("exec-out","run-as",PKG,"cat","shared_prefs/appearance_only_v1.xml")
capture("moss-restart")
choose("Original – bisheriges Design")
capture("original-restored")
# Compare the app area, excluding the moving clock and system navigation.
with Image.open(OUT/"original-home.png") as a, Image.open(OUT/"original-restored.png") as b:
    box=(0,120,a.width,a.height-125)
    diff=ImageChops.difference(a.convert("RGB").crop(box),b.convert("RGB").crop(box))
    pixels=list(diff.getdata())
    changed=sum(max(pixel)>20 for pixel in pixels)/len(pixels)
    print("Original restored changed fraction:",changed)
    assert changed<0.03, "Original was not visually restored"
assert b">original<" in adb("exec-out","run-as",PKG,"cat","shared_prefs/appearance_only_v1.xml")
print("Visual skin switch and restart: PASS")

