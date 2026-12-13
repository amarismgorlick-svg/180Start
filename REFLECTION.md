### From Entry 8 - Twist, Culprit flee movement shortest path (decomp 12)    
The most messy and difficult feature I tried to implement was the Twist/extra feature. At first my goal was to have the culprit flee from the player using the shortest path but I ended up getting my goal a little confused and prompting for implementations that don’t fit that goal. This took multiple reprompts to get accurate.    
### Prompts:    
1st Prompt: "For the twist, the Culprit sprite should "run away" from the player character/the RA Sprite as it moves."
2nd: "The culprit sprite runs away but he ends up cornering himself by running into corners or closed off spaces" 
3rd "The Culprit movement is still not correct. When testing by playing the game, he doesn't seem to run away at all. On level 2 he spun in somewhat of a circle and his movement seems worse than before we even implemented the run away function" 
4th: “He should move all around the map freely as long as it isn't towards the player and once threatened flee from the player in the quickest path as possible”    
### Code:     
Eventually after prompting: In culpritSprite.java chooseFleeStep() method was implemented and a method escapeRunaway() which would allow the Culprit to look ahead to the tiles at the options without considering non-walkable ones.    

escapeRunway(GameGrid grid, int[][] dist, int startRow, int startCol) {
    int r = startRow, c = startCol;
    int cur = dist[r][c], runway = 0;
    while (runway < RUNWAY_DEPTH) {
        int bestD = cur; int bestR = -1, bestC = -1;
        if (grid.isWalkable(r-1, c) && dist[r-1][c] > bestD) { bestD = dist[r-1][c]; bestR = r-1; bestC = c; }
        if (grid.isWalkable(r+1, c) && dist[r+1][c] > bestD) { bestD = dist[r+1][c]; bestR = r+1; bestC = c; }
        if (grid.isWalkable(r, c-1) && dist[r][c-1] > bestD) { bestD = dist[r][c-1]; bestR = r; bestC = c-1; }
        if (grid.isWalkable(r, c+1) && dist[r][c+1] > bestD) { bestD = dist[r][c+1]; bestR = r; bestC = c+1; }
        if (bestR < 0) break;   // dead end → low runway score
        runway++; r = bestR; c = bestC; cur = bestD;
    }
    return runway;    

### Verify:    
After every diff accepted from Qwen, I would run and test. I would run the RA in different paths on the same level to reach the Culprit and try this on each level. I also prompted for JUnit tests to verify the logic for the Culprit choosing a tile.    
### What/Why Failed:    
Failed: When testing levels that had openings between walls that were only one walkable space '.' wide, the Culprit tended to miss it and either walk backwards toward the player, in a circle, or back and forth between two walkable tiles. He was using “greedy” movement where he was trying to choose the furthest tile but a lot of the time this would lead to a dead end. When I was prompting sometimes I would confuse my own goals. I was failing in my specs which also caused scaffold and knowledge gaps. To try to solve this I would test and explain in my prompt what I was running into without offering solutions.    
### Recovery:    
At one point I created a new task and prompted my specifications which correlates to the 4th prompt above. I redefined my prompt and evaluated my spec from the beginning. Next time I might write out in a google doc my draft of a prompt for something more complex like this. This was also a bigger spec that I didn’t separate into smaller steps which I would do next time.
