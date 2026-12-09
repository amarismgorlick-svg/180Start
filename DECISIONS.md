### Name  
Amaris Gorlick    
  
### Added Feature  
The "prankster" or opponent intelligently finds its way: it takes a shortest route away from the player around the map. This changes the difficulty and requires the player to be smarter about the route they take to track down the prankster. It makes the time limit more critical and higher stakes. The tests check ----.  
  
### Decomposition  
|#|Step|Oracle|  
|---|---|---|    
|1|Building grid + RA (player) character renders| eyes  
|2|Arrow-key movement|eyes   
|3|Collision (building walls block)|test+run  
|4|Prankster movement(flees)|eyes+run   
|5|Timer + Vending Machine(adds time)|eyes+run  
|6|Victory + Loss Condition (time run out or catch prankster)|run   
|7|Students(blocks)+Whistle(freezes students)|test+eyes     
|8|Title screen + level display|eyes   
|9|Levels 2 and 3| run   
|10|Animations|eyes    
|11|Twist(Prankster shortest path movement)| run  
|12| JUnit tests|run    

### Tour  
|Requirement|Where to see it|  
|---|---|  
|Two kinds of opponents|The prankster runs from you on every level. Students move left and right and block you from level 2 on.  
|Three kinds of things in the world|Walls block you. Whistles freeze students temporarily. Vending machines give you more time back on the timer.   
|Three stages|Levels 1 to 3. Press Q to skip to the next level.  
|Animation|The RA has a four-frame run cycle. The prankster also has a four-frame run cycle.   
|Twist-shortest-route movement|The prankster takes shortest route from the player around the walls of the dorm building.  

### Entry 1 — <step name>
Prompt(s):   what I asked (paste the key prompt, or summarize)
Result:      ACCEPTED or REJECTED. What the diff changed, in 1–2 lines
Verified by: what I actually did (ran java Main.java, pressed the
             keys, ran the test, watched the window) and what I saw
Went wrong:  nothing / scaffold flake / spec gap / knowledge gap /
             capability limit. What you did next. 

   
### images/sources   