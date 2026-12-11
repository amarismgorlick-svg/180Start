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
|11|Twist(Prankster shortest path movement on grid)| run+test  
|12|Twist(Prankster shortest path movement away from player)| run+test   
|13| JUnit tests|run    

### Tour  
|Requirement|Where to see it|  
|---|---|  
|Two kinds of opponents|The prankster runs from you on every level. Students move left and right and block you from level 2 on.  
|Three kinds of things in the world|Walls block you. Whistles freeze students temporarily. Vending machines give you more time back on the timer.   
|Three stages|Levels 1 to 3. Press Q to skip to the next level.  
|Animation|The RA has a four-frame run cycle. The prankster also has a four-frame run cycle.   
|Twist-shortest-route movement|The prankster takes shortest route from the player around the walls of the dorm building.  

### Entry 1 — <Grid build>
Prompt(s):   "Create a Java pacman style game grid for a top down 2D game."
Result:      Rejected. It recreated pacmans whole grid with collectibles when I meant for just the grid layout of walls and walkable space. Re-prompted: "The grid is pacman style in the way that it plays, with walls and places to walk without escaping out of frame. But there are no collectables or doors yet. So only walkable empty floor and wall." Second diff: ACCEPTED; the agent used my specifications to recreate the grid with only two floor types.
Verified by: Ran java Main.java, watched the window. I saw
Went wrong:  nothing

### Entry 2 — <Character renders>
Prompt(s):   "in Main.java map pass pixel coordinates from 'R' in GameGrid into PixelSprite("RA.png", ). Dont add movement yet"
Result:      Accepted. It created helper methods in GameGrid to compute the locations of a target char which will be used to map the RA onto the R grid spot. Re-prompted: "The grid is pacman style in the way that it plays, with walls and places to walk without escaping out of frame. But there are no collectables or doors yet. So only walkable empty floor and wall." Second diff: ACCEPTED; the agent used my specifications to recreate the grid with only two floor types.
Verified by: Ran java Main.java, watched the window. I saw
Went wrong:  nothing


-Using my GameGrid, GamePanel and Sprite interface, create GridSprite using Sprite that makes walls one gray color and walkable  floor one black color scaled to the int parameters in draw(Graphics2D g, double x, double y, int frameW, int frameH). Don't add character sprites or movement yet

-error with eyes after trying to redner sprites and grid just showed two big off center white boxes. qwen changed how it calculated and add null catch errors, showed the next time
-finally got sprites rendered but they are "jumping up and down" "I can now see the sprites but it looks as if they are jumping up and down"

-Use swing key inputs to use w to move sprite RA forward without going outside or onto the grid walls. Only allow the sprite to walk on the walkable tiles


   
### images/sources   
Used piskelapp sprite tool to draw all prites https://www.piskelapp.com/p/create/sprite/