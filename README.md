# Painless Prep Application
**Description**: Painless Prep is an application being developed to help reduce the time and energy investment needed for painters during the process of measuring windows so that they can be properly covered during the painting process.<br/>
**How to use the application**: The user must first login or sign up before accessing the main features of the app. Once logged in, the user must calibrate their camera using an Aurco checkerboard. Once the calibration has been complete, user can measure window panes to get an accurate measurement. To measure window panes, user must place Aruco markers in the corners of the panes. Once an accurate measurement has been recorded, user can give a name to the window it captured and how many panes it has.
# Milestone 1 Release Notes
-Refactored code by splitting up the logic and the UI (All were in one file before), there is no loss of functionality in the app and everything works.<br/>
-Migrated UI from XML to Jetpack Compose<br/>
-Welcome screen created<br/>
-Sign in screen created<br/>
-Jobs Screen created<br/>
We decided to work on the UI elements while refactoring the code because it was one of the sponsor's main focus and we wanted to get screens ready for future milestones.</br>
# Milestone 2 Release Notes
-Improved the Camera UI surrounding the aruco markers<br/>
-Created a Sign up page<br/>
-Improved Jobs screen according to what the sponsor wanted<br/>
-Added Navigation between screens<br/>
</br>
Other Branches reviewer should checkout: **determine-confidence-of-capture**</br>
What this branch does is it gives a confidence value that lets users know their Aruco markers are being detected correctly. It will change colors depending on the confidence value/placement of the aruco markers. </br>
# Milestone 3 Release Notes
-Created a database to store user data about Houses, Rooms, and Windows </br>
-Connected the front end to the database </br>
-Implemented the determining confidence feature </br>
-Improved the UI further by implementing the colors of the sponsor's brand </br>
-Now averages width/height by the last 10 captures</br>
</br>
We decided to work more on the UI and improving the measuring system alongside the new database system so it aligns more with what the sponsors wanted and we had time to fit it in so we completed that work </br>
# Milestone 4 Release Notes
-Added pricing formula to the app so it can easily be changed when we have official pricing.</br>
-Added the prices to the UI in Project Details screen and Jobs screen. Also updates every time a measurement is added or deleted.</br>
-Added the user interface elements the sponsor wanted (Dropdown menu, etc.)</br>
-Added edit feature for Houses/Rooms/Windows.</br>
-Modified code regarding measurements to help with getting better accuracy.</br>

Branches to review: **window-pane-amount**</br>
This branch lets users enter the amount of panes they have on a window and save it to the database. Price is also updated to reflect it. </br>
</br>
Other than the ability to see the pricing of measurements, we also added some user interface, database elements, and improvement of accuracy that the sponsors wanted since we talked about these features in the last meetings.
# Milestone 5 Release Notes
-Setup Firebase Authentication</br>
-Added authentication functions for user interface</br>
-Added authentication logic for login screen</br>
-Added authentication logic for signup screen</br>
-Added and setup Firestore functions to collect signup information for a user profile(not email or password)</br>
</br>
We planned to also have a payment system during this milestone but the sponsors were not ready to add payment yet so we only set up a backend for user accounts instead.

# Group Members
Ian Hundahl<br/>
Thomas Nguyen<br/>
Nicholas Tran<br/>
Landon Magana<br/>


        
        
