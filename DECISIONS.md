### Name  
Amaris Gorlick    
  
### Added Feature  
The "culprit" or opponent intelligently finds its way: it takes a shortest route away from the player around the map. This changes the difficulty and requires the player to be smarter about the route they take to track down the culprit in time. It makes the time limit more critical and higher stakes. The tests check ----.  
  
### Decomposition  
|#|Step|Oracle|   
|---|---|---|    
|1|Building grid + character renders| eyes   
|2|Letter-key movement (WASD)|eyes   
|3|Collision (building walls that block)|test+run   
|4|Prankster + Student movement using swing timer(flees)|eyes+run   
|5|Game Timer + Vending Machine(adds time)|eyes+run     
|6|Victory + Loss Condition (time run out or catch prankster)|run   
|7|Student affect(freezes RA)+Whistle affect(freezes students)|test+eyes     
|8|Title screen + level display(status)|eyes   
|9|Levels 2 and 3| run   
|10|Animations|eyes    
|11|Twist(Prankster movement away from player)| run+test  
|12|Twist(Prankster shortest path movement away from player)| run+test   
|13|JUnit tests|run    

### Tour  
|Requirement|Where to see it|  
|---|---|  
|Two kinds of opponents|The culprit moves around the floor. Students move around the floor randomly and freeze you temporarily when touched.  
|Three kinds of things in the world|Walls block you. Whistles freeze students temporarily. Vending machines give you more time back on the timer. Each vending machine and whistle is one time use for the level, all vending machines add 5 seconds.   
|Three stages|Levels 1 to 3. Press Q to skip to the next level, R to restart.  
|Win/Loss| Catch the Culprit by stepping on the the same tile at the same time on each floor to win, lose by running out of time.    
|Restarting|After any loss or after winning the 3rd level the player can press a return button to go back to the title screen and play again.    
|Animation|The RA faces backwards or forwards depnding on moving with W or S. The culprit faces forward and back when it moves in the same way. The vending machine changes to look "empty" when touched by player       
|Twist-shortest-route movement|The culprit takes shortest route away from the player around the walls of the dorm building.  
|Extra Features|Q to skip to the next level, on the last level (3) skipping shows the winning message. To play with a better fitting screen in EdLesson read bottom of README for directions.        

### Entry 1 — Grid build (decomp 1)
Prompt(s): "Create a Java pacman style game grid for a top down 2D game."   
Result: Rejected. It recreated Pacman's whole grid with mapping of collectibles and ghosts when this was not my intended meaning. Re-prompted: "The grid is pacman style in the way that only the map is layed out, with walls and places to walk without escaping out of frame. But there are no collectables, doors, or sprites yet. So only walkable empty floor and wall." Second diff: ACCEPTED; the agent used my pecifications to recreate the grid with only walkable floor using '.' and walls using '#'.   
Verified by: Looked at code. Saw the grid was made with additional elements and unnecesary additions   
Went wrong: spec gap. I was not specific enough with my word choice and example. Using "Pacman style" was a broad example and led Qwen to implement features it thought I was asking for, but wasn't.   
   
### Entry 2 - Grid render (decomp 1)  
Prompt: "Using my GameGrid, GamePanel and Sprite interface, create GridSprite using Sprite that makes walls one gray color and walkable  floor one black color scaled to the int parameters in draw(Graphics2D g, double x, double y, int frameW, int frameH). Don't add character sprites or movement yet."   
Result: Rejected. --. Re-prompted: --- Second diff: ACCEPTED, qwen changed how it calculated and add null catch errors.   
Verified by: Ran java Main.java, watched the window. I saw two off center white squares   
Went wrong: --- Re ran: could see the grid with correct colors and placement.
   
### Entry 3 — Character renders (decomp 1)
Prompt(s): "in Main.java map pass pixel coordinates from 'R' in GameGrid into PixelSprite("RA.png", ) and 'C' into PixelSprite into ("Culprit.png", ). Dont add movement yet"   
Result: Accepted. Qwen created helper methods in GameGrid to compute the locations of a target char which will be used to map the RA onto the R grid spot. It then used the same logic for the helper method to map the Culprit sprite onto the C char on the correct location.    
Verified by: Ran java Main.java, watched the window. The renders of the two sprites were in the correct locations, but they were "bouncing up and down" on the map.    
Went wrong: Realized nothing. I hadn't realized the starter code included animation for the sprites that I hadn't yet removed or changed. This was not an issue with the Qwen output. 

### Entry 4 — Character Movement (decomp 2)
Prompt(s): "Use swing key inputs to use W to move sprite RA forward without going outside or onto the grid walls. Only allow the sprite to walk on the walkable tiles" 2nd prompt after 1st prompt success: "Now do the same for the RA sprite so that it come move back with S, right with D, and left with A"    
Result: Accepted the first diff, so then reprompted to apply the logic to the other needed keys. It used Swing to bind the keys ( W, A, S, D) to the corresponding keyboard letter and added it to gamepanel.        
Verified by: Ran java Main.java, used WASD keys to try to move sprite into/out of every wall. and into every walkable space. Also tested the space where the Culprit was to make sure it was considered walkable as well. The sprite could only access the walkable tiles and was not able to leave the enclosed game grid (correct).
Went wrong: nothing.  

### Entry 4 — Swing timer for non player character sprite movement (decomp 4)
Prompt(s): "Implement a swing timer in Game Panel for game movement that  will control sprite movement and repaints. do not add any movement and do not remove any current sprite movement or wall logic"  "Using the swing timer, Every few ticks to keep the sprites movement speed reasonable, move the culprit sprite to a randmom valid neighboring tile. No walls. Do not affect the RA sprite" " Ok it works but since its random he takes a stepback to where he was orginally and the aprite takes a whle to cover alrge distance. can we change the odds to favor a direction other than where he just came from?"
Result: Accepted. It used Swing to build the timer and correctly m ----
Verified by: Ran java Main.java, watched the sprites movement and watched to check that the sprite could only access the walkable tiles (correct).
Went wrong: nothing based on what I asked. But I decided to favor any movement apart from back where the sprite just stepped from.   

### Entry 5 - Vending Machine (decomp 5)
Prompt(s): "Now make a new sprite (i havent made the image yet) that will be added to the grid like the others. This sprite wont move but should still be considered a walkable space. When walked on it should add 5 sec to the timer we just made" "Make the vending machine sprites use VendingMachine.png as the image and when any other sprites step onto that tile, they should be visible over the machine" then "Make my vending machine sprite art larger to be a more appropriate size without changing my art"
Result: Accepted. VendingMachineSprite now uses the correct png as a constant. a background player was added for GamePanel which is painted any other sprites so any sprite standing on a machine tile is shown on top. The vending machine sprite was resized and rendered as frutniture so it fits better.
Verified by: run + test
Went wrong: nothing

### Entry 6 - Victory Condition (decomp 6)    
Prompt(s): "Now lets make a victory condition, if the player steps on the same tile as the culprit at the same time (hit one another) then the player wins if this happens before the clock that doesnt control sprite movement hits 0"    
Result: Accepted. GamePanel tracks the Culprit to check when the RA and Culprit sprites share the same tile while the timer still has time left. When found, it sets playerWon, stops the game timer which freezes all movement and shows the winning message.   
Verified by: test+ run   
Went wrong: nothing    

### Entry 7 - Animations (decomp 8)

### Entry 8 - Twist, Culprit flee movement shortest path (decomp 12)
Prompt(s): 
Result:
Verified by:
Went Wrong:
 

-Add a new Sprite (StudentSprite) using Student.png as the image. It should have the same movement method as Culprit and spawn where the S are on the grid. These tiles should still be considered walkable
-Ok the Student sprites should be able to run into the RA as well and freeze the RA for  a few seconds. They shouldn't affect the Culprit and the vending machine. They will also continue to move after the RA freezes.

-Ok now lets make a new Sprite "VendingMachine" Im currently working on the image. But this should be inside the grid bound and still be considered walkable
-When only the RA sprite steps on the tile with the vending machine sprite and the vending machine is "full" make the vending machine look empty using my EmptyMachine.png. Only when the vending machien is not already empty. If they step on it before its empty add five seconds to the timer. not the timer that contributes to sprite movement

-Now lets add another new sprite similar to the way the vending machine works called "Whistle" using my Whistle.png as the render. There should be one or two on the game map that when stepped on by RA (still a walkable tile) freeze the student sprites movement for a reasonable amount of time. Doesnt affect RA, Culprit, or clock. once stepped on it visibly dissapears and cant add that affect again

- Now lets make a title screen that shows before the user gets to the actual game level. It should have a button to start, a title "Catch the South Hall Smoker", a rules button, and a controls button. Dont implement the button clicks yet just make the title screen
-i dont htink you support images so heres the idea ok wait can you structure it a little more like this with the start being an actual button and the rest being text. also make the title screen look similar to a wanted poster with the reward being 5k as you are trying to "catch the culprit"
-Ok lets change the format a bit. The text on catch the south hall smoker doesnt fully fit so resize that to fit. then remove rules. under start add this description "Catch the culprit before time runs out and he escapes amidst the chaos of the fire alarm! Watch out for frantic students." then put the controls right under that. under controls explain them : -WASD to move the RA -Q to skip levels -R to restart. dont implement any of this yet though only the looks
-all the text is off center and some doesnnt fit. and fix the grammar
-Now lets implement a working start button. Once start is pressed the player should be able to see the level and move their character like before we implemented the title. The timer should start whe start is pressed as well

-Implement a display for the clock that checks the win condition so the player can see how much time they have left while they are playing the level

-Implement a first level with all the same function, but make it more like an introductory level with a simpler layout and less power ups and studnets



### images/sources
Used piskelapp sprite tool to draw all prites (floor, RA, Student, Vending machine, whistle) https://www.piskelapp.com/p/create/sprite/   
Qwen3 used my drawings from piskelapp to make the animation.     
Qwen3 used Graphics2D for the the look of the walls  