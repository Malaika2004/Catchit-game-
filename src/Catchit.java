import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.net.URL;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;

// ================= USER & DATABASE CLASSES =================

/**
 * Represents a single user profile containing credentials and high score.
 * This class is serializable for storage in the file system.
 */
class User {
    String username;
    String password;
    int highScore;

    /**
     * Constructor for creating a new User object.
     * @param username The user's unique identifier.
     * @param password The user's password (stored in plaintext for simplicity).
     * @param highScore The user's current highest score achieved.
     */
    public User(String username, String password, int highScore) {
        this.username = username;
        this.password = password;
        this.highScore = highScore;
    }

    /**
     * Converts the User object into a comma-separated string format for file storage.
     * @return String representation of the user data (username,password,highScore).
     */
    @Override
    public String toString() {
        return username + "," + password + "," + highScore;
    }
}

/**
 * Manages the storage, retrieval, and updating of user data
 * through a simple file-based mechanism (users.txt).
 */
class UserDatabase {
    // In-memory map to quickly access user data by username.
    private static final Map<String, User> db = new HashMap<>();
    // Path to the file where user data is persistently stored.
    private static final Path STORAGE = Paths.get("users.txt");

    // Static initializer block: loads data from the file when the class is first loaded.
    static { loadFromFile(); }

    /**
     * Loads user data from the 'users.txt' file into the in-memory map.
     * Uses synchronization to ensure thread safety during file access.
     */
    private static synchronized void loadFromFile() {
        db.clear(); // Clear existing data before loading
        if (Files.exists(STORAGE)) {
            try (BufferedReader r = Files.newBufferedReader(STORAGE)) {
                String line;
                while ((line = r.readLine()) != null) {
                    line = line.trim();
                    if (line.isEmpty()) continue;
                    String[] parts = line.split(",", 3);
                    if (parts.length < 3) continue;

                    String user = parts[0], pass = parts[1];
                    int score = 0;
                    try { score = Integer.parseInt(parts[2]); } catch (NumberFormatException ignored) {}

                    db.put(user, new User(user, pass, score));
                }
            } catch (IOException ex) {
                System.err.println("Failed to read users.txt: " + ex.getMessage());
            }
        } else {
            // Create the file if it doesn't exist
            try { Files.createFile(STORAGE); } catch (IOException ignored) {}
        }
    }

    /**
     * Saves all current user data from the in-memory map back to the 'users.txt' file.
     * Uses a temporary file and atomic move for safer file updates.
     */
    private static synchronized void saveToFile() {
        Path tmp = STORAGE.resolveSibling("users_tmp.txt");
        try (BufferedWriter w = Files.newBufferedWriter(tmp)) {
            for (User u : db.values()) {
                w.write(u.toString());
                w.newLine();
            }
            w.flush();
            // Atomically replace the old file with the new one
            Files.move(tmp, STORAGE, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException ex) {
            System.err.println("Failed to save users.txt: " + ex.getMessage());
        } finally {
            // Cleanup temporary file in case of failure
            try { Files.deleteIfExists(tmp); } catch (IOException ignored) {}
        }
    }

    /**
     * Attempts to register a new user.
     * @param username The new username.
     * @param password The new password.
     * @return true if registration was successful (username is unique), false otherwise.
     */
    public static synchronized boolean register(String username, String password) {
        if (username == null || password == null) return false;
        username = username.trim();
        if (username.isEmpty() || db.containsKey(username)) return false;

        db.put(username, new User(username, password, 0));
        saveToFile();
        return true;
    }

    /**
     * Attempts to log in a user.
     * @param username The username provided.
     * @param password The password provided.
     * @return A copy of the User object if credentials are valid, null otherwise.
     */
    public static synchronized User login(String username, String password) {
        if (username == null) return null;
        User u = db.get(username.trim());
        // Check if user exists and password matches
        if (u != null && u.password.equals(password)) {
            // Return a copy to prevent accidental modification of the stored object
            return new User(u.username, u.password, u.highScore);
        }
        return null;
    }

    /**
     * Updates a user's high score if the new score is higher than the stored one.
     * @param username The username to update.
     * @param score The new score achieved.
     */
    public static synchronized void updateScore(String username, int score) {
        if (username == null) return;
        User u = db.get(username);
        if (u != null) {
            u.highScore = Math.max(u.highScore, score);
            saveToFile();
        }
    }

    /**
     * Retrieves a copy of a User object by username.
     * @param username The username to find.
     * @return A copy of the User object, or null if not found.
     */
    public static synchronized User getUserCopy(String username) {
        User u = db.get(username);
        return u == null ? null : new User(u.username, u.password, u.highScore);
    }
}

// ================= UI THEME CLASS =================

/**
 * Defines all the color constants used for the application's pastel theme,
 * including different dynamic themes based on score (Morning, Evening, Night).
 */
class Theme {
    // Default Warm Pastel theme colors
    public static final Color DEFAULT_BG = new Color(0xFF,0xF4,0xE5);      // Background
    public static final Color DEFAULT_BUTTON = new Color(0xFF,0xCF,0xA8);  // Button color
    public static final Color DEFAULT_TEXT = new Color(0x5C,0x3B,0x1E);    // Dark text color

    // Morning Theme colors (Score >= 10)
    public static final Color MORNING_BG_TOP = new Color(135, 206, 235); // Sky Blue
    public static final Color MORNING_BG_BOTTOM = new Color(255, 255, 150); // Light Yellow
    public static final Color MORNING_TEXT = new Color(50, 50, 100);
    public static final Color MORNING_SUN = new Color(255, 223, 0);

    // Evening Theme colors (Score >= 20)
    public static final Color EVENING_BG_TOP = new Color(255, 160, 122); // Salmon
    public static final Color EVENING_BG_BOTTOM = new Color(255, 218, 185); // Peach
    public static final Color EVENING_TEXT = new Color(80, 40, 0);
    public static final Color EVENING_SUNSET = new Color(255, 100, 50);

    // Night Theme colors (Score >= 30)
    public static final Color NIGHT_BG_TOP = new Color(25, 25, 112); // Midnight Blue
    public static final Color NIGHT_BG_BOTTOM = new Color(70, 130, 180); // Steel Blue
    public static final Color NIGHT_TEXT = Color.WHITE;
    public static final Color NIGHT_MOON = new Color(240, 240, 240);
    public static final Color NIGHT_STAR = new Color(255, 255, 200, 180);

    // Color palette for the falling balls
    public static final Color[] BALL_PALETTE = {
            new Color(255,150,150), // Reddish Pastel
            new Color(180,255,220), // Greenish Pastel
            new Color(220,180,255), // Purplish Pastel
            new Color(255,220,150)  // Yellowish Pastel
    };
}

// ================= SOUND MANAGER CLASS =================

/**
 * Handles playing and stopping the game's background music.
 */
class SoundManager {
    private Clip clip; // Clip object to hold the audio data

    /**
     * Locates and plays the background music in a continuous loop.
     * Looks for 'background.wav' in the classpath or current directory.
     */
    public void playBackgroundMusic() {
        try {
            // Attempt to find the file in the classpath (e.g., resources folder)
            URL soundURL = getClass().getResource("/background.wav");
            if (soundURL == null) {
                // Fallback: check the current working directory
                File file = new File("background.wav");
                if (file.exists()) { soundURL = file.toURI().toURL(); } else { System.err.println("❌ background.wav not found. Audio disabled."); return; }
            }

            AudioInputStream audioStream = AudioSystem.getAudioInputStream(soundURL);
            clip = AudioSystem.getClip();
            clip.open(audioStream);
            clip.loop(Clip.LOOP_CONTINUOUSLY); // Loop the music indefinitely
            clip.start();
        } catch (Exception e) {
            System.err.println("Error playing sound: " + e.getMessage());
        }
    }

    /**
     * Stops the currently playing background music and closes the clip.
     */
    public void stopMusic() {
        if (clip != null && clip.isRunning()) {
            clip.stop();
            clip.close();
        }
    }
}


// ================= LOGIN PANEL =================

/**
 * The initial screen for user login, registration, or playing as a guest.
 */
class LoginPanel extends JPanel {

    public LoginPanel(Consumer<User> onSuccess) {
        setLayout(new GridBagLayout());
        setBackground(Theme.DEFAULT_BG);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(8, 8, 8, 8);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JLabel lblTitle = new JLabel("CatchIt!");
        lblTitle.setFont(new Font("SansSerif", Font.BOLD, 28));
        lblTitle.setForeground(Theme.DEFAULT_TEXT);
        gbc.gridx=0; gbc.gridy=0; gbc.gridwidth=2;
        add(lblTitle,gbc);
        gbc.gridwidth=1;

        JTextField username = new JTextField(14);
        username.setBorder(BorderFactory.createLineBorder(new Color(200,200,200), 2));
        JPasswordField password = new JPasswordField(14);
        password.setBorder(BorderFactory.createLineBorder(new Color(200,200,200), 2));

        JButton loginBtn = styledButton("Login");
        JButton registerBtn = styledButton("Register");
        JButton guestBtn = styledButton("Play as Guest");

        gbc.gridx = 0; gbc.gridy = 1; add(new JLabel("Username:"), gbc);
        gbc.gridx = 1; add(username, gbc);
        gbc.gridx = 0; gbc.gridy = 2; add(new JLabel("Password:"), gbc);
        gbc.gridx = 1; add(password, gbc);

        JPanel buttonRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 0));
        buttonRow.setOpaque(false);
        buttonRow.add(loginBtn); buttonRow.add(registerBtn); buttonRow.add(guestBtn);
        gbc.gridx = 0; gbc.gridy = 3; gbc.gridwidth = 2; add(buttonRow, gbc);

        // ----------------- LOGIN -----------------
        loginBtn.addActionListener(a -> {
            String userText = username.getText().trim();
            String passText = new String(password.getPassword());
            if (userText.isEmpty() || passText.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Enter username and password", "Login", JOptionPane.WARNING_MESSAGE);
                return;
            }
            User u = UserDatabase.login(userText, passText);
            if (u != null) onSuccess.accept(u);
            else JOptionPane.showMessageDialog(this, "Incorrect username or password", "Login failed", JOptionPane.WARNING_MESSAGE);
        });

        // ----------------- REGISTER -----------------
        registerBtn.addActionListener(a -> {
            JDialog dialog = new JDialog(SwingUtilities.getWindowAncestor(this), "Register or Play as Guest", Dialog.ModalityType.APPLICATION_MODAL);
            dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
            dialog.setSize(380, 240);
            dialog.setLocationRelativeTo(this);

            JPanel p = new JPanel(new GridBagLayout());
            p.setBackground(Theme.DEFAULT_BG);
            GridBagConstraints dgbc = new GridBagConstraints();
            dgbc.insets = new Insets(6, 6, 6, 6);
            dgbc.fill = GridBagConstraints.HORIZONTAL;

            JLabel title = new JLabel("Create Account");
            title.setFont(new Font("SansSerif", Font.BOLD, 16));
            title.setForeground(Theme.DEFAULT_TEXT);
            dgbc.gridx=0; dgbc.gridy=0; dgbc.gridwidth=2; p.add(title,dgbc); dgbc.gridwidth=1;

            JTextField regUser = new JTextField(14);
            JPasswordField regPass = new JPasswordField(14);
            JButton doRegister = styledButton("Register & Play");
            JButton playGuest = styledButton("Play as Guest");

            dgbc.gridx = 0; dgbc.gridy = 1; p.add(new JLabel("New username:"), dgbc);
            dgbc.gridx = 1; p.add(regUser, dgbc);
            dgbc.gridx = 0; dgbc.gridy = 2; p.add(new JLabel("New password:"), dgbc);
            dgbc.gridx = 1; p.add(regPass, dgbc);

            JPanel row = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 0));
            row.setOpaque(false); row.add(doRegister); row.add(playGuest);
            dgbc.gridx=0; dgbc.gridy=3; dgbc.gridwidth=2; p.add(row,dgbc);

            dialog.add(p);
            dialog.setResizable(false);

            // ----------- REGISTRATION LOGIC + PASSWORD VALIDATION -----------
            doRegister.addActionListener(ev -> {
                String ru = regUser.getText().trim();
                String rp = new String(regPass.getPassword());

                if (ru.isEmpty() || rp.isEmpty()) {
                    JOptionPane.showMessageDialog(dialog, "Enter username and password", "Register", JOptionPane.WARNING_MESSAGE);
                    return;
                }

                // ⭐ Password validation added here ⭐
                if (!isValidPassword(rp)) {
                    String msg = """
                        <html>
                        Password must be at least 8 characters and include:<br>
                        - One uppercase letter (A-Z)<br>
                        - One lowercase letter (a-z)<br>
                        - One digit (0-9)<br>
                        - One special character (!@#$%^&*)<br>
                        </html>
                        """;
                    JOptionPane.showMessageDialog(dialog, msg, "Weak Password", JOptionPane.WARNING_MESSAGE);
                    return;
                }

                if (UserDatabase.register(ru, rp)) {
                    JOptionPane.showMessageDialog(dialog, "Registered! Starting game...", "Registered", JOptionPane.INFORMATION_MESSAGE);
                    dialog.dispose();
                    onSuccess.accept(UserDatabase.getUserCopy(ru));
                } else {
                    JOptionPane.showMessageDialog(dialog, "Username exists or invalid", "Register failed", JOptionPane.WARNING_MESSAGE);
                }
            });

            playGuest.addActionListener(ev -> {
                dialog.dispose();
                String guestName = "Guest" + new Random().nextInt(9000) + 1000;
                onSuccess.accept(new User(guestName, "", 0));
            });

            dialog.setVisible(true);
        });

        guestBtn.addActionListener(a -> {
            String guestName = "Guest" + new Random().nextInt(9000) + 1000;
            onSuccess.accept(new User(guestName, "", 0));
        });

        password.addActionListener(a -> loginBtn.doClick());
    }

    // ----------------- PASSWORD VALIDATION FUNCTION -----------------
    private boolean isValidPassword(String pwd) {
        if (pwd == null || pwd.length() < 8) return false;

        boolean upper=false, lower=false, digit=false, special=false;

        for (char c : pwd.toCharArray()) {
            if (Character.isUpperCase(c)) upper = true;
            else if (Character.isLowerCase(c)) lower = true;
            else if (Character.isDigit(c)) digit = true;
            else special = true;
        }
        return upper && lower && digit && special;
    }

    private JButton styledButton(String text) {
        JButton b = new JButton(text);
        b.setBackground(Theme.DEFAULT_BUTTON);
        b.setForeground(Theme.DEFAULT_TEXT.darker());
        b.setFocusPainted(false);
        b.setBorder(BorderFactory.createLineBorder(Theme.DEFAULT_TEXT, 2));
        return b;
    }
}

// ================= MENU PANEL =================

/**
 * The game settings screen where difficulty and number of balls are chosen.
 */
class MenuPanel extends JPanel {
    /**
     * Sets up the game menu screen.
     * @param onStartGame Callback function executed when the Start Game button is pressed,
     * passing the chosen difficulty and number of balls.
     */
    public MenuPanel(BiConsumer<Integer, Integer> onStartGame) {
        setLayout(null); // Using null layout for absolute positioning
        setBackground(Theme.DEFAULT_BG);

        // Title
        JLabel title = new JLabel("CatchIt!");
        title.setFont(new Font("SansSerif", Font.BOLD, 36));
        title.setForeground(Theme.DEFAULT_TEXT);
        title.setBounds(110, 30, 300, 50);
        add(title);

        // Difficulty Input
        JLabel difficultyLabel = new JLabel("Difficulty (1-10):");
        difficultyLabel.setForeground(Theme.DEFAULT_TEXT);
        difficultyLabel.setBounds(70, 150, 140, 25);
        JTextField difficultyField = new JTextField("3");
        difficultyField.setBounds(220, 150, 60, 25);

        // Number of Balls Input
        JLabel ballsLabel = new JLabel("Number of Balls (1-3):");
        ballsLabel.setForeground(Theme.DEFAULT_TEXT);
        ballsLabel.setBounds(70, 190, 160, 25);
        JTextField ballsField = new JTextField("1");
        ballsField.setBounds(220, 190, 60, 25);

        // Start Button
        JButton startBtn = styledButton("Start Game");
        startBtn.setBounds(130, 250, 220, 44);

        add(difficultyLabel); add(difficultyField);
        add(ballsLabel); add(ballsField);
        add(startBtn);

        // Start button action: validate input and start game
        startBtn.addActionListener(a -> {
            try {
                int diff = Integer.parseInt(difficultyField.getText().trim());
                int balls = Integer.parseInt(ballsField.getText().trim());
                // Clamp difficulty between 1 and 10
                if (diff < 1) diff = 1; if (diff > 10) diff = 10;
                // Validate balls count
                if (balls < 1 || balls > 3) {
                    JOptionPane.showMessageDialog(this,"Balls must be between 1 and 3");
                    return;
                }
                onStartGame.accept(diff, balls);
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this,"Enter valid numbers!");
            }
        });
    }

    /**
     * Creates a standardized, styled button for the menu screen.
     * @param text The text to display on the button.
     * @return The styled JButton.
     */
    private JButton styledButton(String text) {
        JButton b = new JButton(text);
        b.setBackground(Theme.DEFAULT_BUTTON);
        b.setForeground(Theme.DEFAULT_TEXT.darker());
        b.setFocusPainted(false);
        b.setBorder(BorderFactory.createLineBorder(Theme.DEFAULT_TEXT, 2));
        return b;
    }
}

// ================= ABSTRACT GAME OBJECT =================

/**
 * Base class for all drawable and updatable elements in the game (Ball, Basket).
 */
abstract class GameObject {
    protected int x,y,width,height;
    public abstract void draw(Graphics2D g);
    public abstract void update();
}

// ================= BALL CLASS =================

/**
 * Represents the falling objects that the player must catch or avoid.
 */
class Ball extends GameObject {
    protected int speed;
    protected int panelWidth,panelHeight;
    protected Color color;
    protected Random random = new Random();
    // Special ball flags
    protected boolean isExtraLife=false,isBomb=false,isDiamond=false;
    protected int floatDir=1; // Used for diamond balls horizontal movement

    /**
     * Constructor for a new ball.
     * @param panelWidth The width of the game area.
     * @param panelHeight The height of the game area.
     * @param speed The vertical speed based on game difficulty.
     */
    public Ball(int panelWidth,int panelHeight,int speed) {
        this.panelWidth=Math.max(1,panelWidth);
        this.panelHeight=Math.max(1,panelHeight);
        this.speed=Math.max(1,speed);
        this.width=30;
        this.height=30;
        this.color=Theme.BALL_PALETTE[randomIndex() % Theme.BALL_PALETTE.length];
        resetPosition();
    }

    // Helper for safe random index generation
    private int randomIndex(){ return Math.abs(new Random().nextInt()); }

    /**
     * Draws the ball, including special visual effects for power-ups/hazards.
     */
    @Override
    public void draw(Graphics2D g) {
        // Draw Diamond (catch/magnet power-up) as a diamond shape
        if(isDiamond){
            g.setColor(color);
            int[] px={x+width/2,x+width,x+width/2,x};
            int[] py={y,y+height/2,y+height,y+height/2};
            g.fillPolygon(px,py,4);
        }
        // Draw regular ball as an oval with a shadow effect
        else {
            g.setColor(color);
            g.fillOval(x,y,width,height);
            g.setColor(new Color(0,0,0,40));
            g.fillOval(x+3,y+3,width,height);
        }

        // Draw visual indicators for special balls
        if(isExtraLife){ g.setColor(new Color(255,255,0,120)); g.fillOval(x-6,y-6,width+12,height+12); }
        if(isBomb){ g.setColor(new Color(0,0,0,160)); g.fillOval(x-4,y-4,width+8,height+8); }
    }

    /**
     * Updates the ball's position (vertical movement, horizontal movement for diamonds).
     */
    @Override
    public void update() {
        y+=speed; // Move down

        // Horizontal float for diamond balls
        if(isDiamond){
            x+=floatDir;
            if(x<=0 || x+width>=panelWidth) floatDir*=-1;
        }

        // If ball falls off the screen, reset it
        if(y>panelHeight) resetPosition();
    }

    /**
     * Resets the ball's position to a random x-coordinate above the screen,
     * and clears all special flags.
     */
    public void resetPosition(){
        x = random.nextInt(Math.max(1, panelWidth - width));
        y = -random.nextInt(120) - height; // Start slightly above the screen
        isExtraLife = false;
        isBomb = false;
        isDiamond = false;
        color = Theme.BALL_PALETTE[new Random().nextInt(Theme.BALL_PALETTE.length)];
        floatDir = (new Random().nextBoolean())?1:-1;
    }

    /**
     * Gets the collision boundary of the ball.
     * @return A Rectangle representing the ball's boundaries.
     */
    public Rectangle getBounds(){ return new Rectangle(x,y,width,height); }

    /**
     * Updates panel size dependent variables.
     */
    public void setPanelSize(int w,int h){
        panelWidth=w;
        panelHeight=h;
        if(x+width>panelWidth)x=panelWidth-width;
        if(y+height>panelHeight)y=panelHeight-height;
    }
}

// ================= BASKET CLASS =================

/**
 * Represents the player-controlled basket at the bottom of the screen.
 */
class Basket extends GameObject {
    int panelWidth, moveSpeed, magnetTime=0; // magnetTime counts down the magnet power duration

    /**
     * Constructor for the basket.
     * @param panelWidth The width of the game area.
     * @param panelHeight The height of the game area.
     * @param moveSpeed The speed at which the basket moves horizontally.
     */
    public Basket(int panelWidth,int panelHeight,int moveSpeed){
        this.panelWidth=panelWidth;
        this.moveSpeed=Math.max(1,moveSpeed);
        this.width=110;
        this.height=28;
        this.x=(panelWidth-width)/2;
        this.y=panelHeight-90; // Position near the bottom
    }

    /**
     * Draws the basket with a wooden/pastel appearance.
     */
    @Override
    public void draw(Graphics2D g){
        g.setColor(new Color(190,140,100)); // warm pastel brown
        g.fillRoundRect(x,y,width,height,18,18); // Main basket body
        g.setColor(new Color(210,170,130));
        g.fillRect(x+6,y+height/2,width-12,height/2-6); // Inner area

        // Handle
        g.setColor(new Color(140,90,50));
        g.setStroke(new BasicStroke(3));
        g.drawLine(x+8,y+8,x+width-8,y+8);

        // Magnet visual effect
        if(magnetTime>0){
            g.setColor(new Color(150,200,255,60));
            g.fillOval(x-50,y-60,width+100,height+120);
        }
    }

    /**
     * Updates the basket state (decrements magnet duration).
     */
    @Override
    public void update(){
        if(magnetTime>0) magnetTime--;
    }

    /**
     * Starts the magnet power-up.
     * @param frames The duration (in game frames) the magnet will be active.
     */
    public void activateMagnet(int frames){
        magnetTime=frames;
    }

    /**
     * Checks if the magnet power-up is currently active.
     * @return true if magnet is active, false otherwise.
     */
    public boolean isMagnetActive(){
        return magnetTime>0;
    }

    /**
     * Gets the collision boundary of the basket.
     * @return A Rectangle representing the basket's boundaries.
     */
    public Rectangle getBounds(){
        return new Rectangle(x,y,width,height);
    }

    /**
     * Moves the basket to the left, respecting the panel boundary.
     */
    public void moveLeft(){
        x -= (int)(moveSpeed * 1.2);
        if(x<0) x=0;
    }

    /**
     * Moves the basket to the right, respecting the panel boundary.
     */
    public void moveRight(){
        x += (int)(moveSpeed * 1.2);
        if(x+width>panelWidth) x=panelWidth-width;
    }

    /**
     * Updates panel size dependent variables.
     */
    public void setPanelSize(int w,int h){
        panelWidth=w;
        y=h-90;
        if(x+width>panelWidth)x=panelWidth-width;
    }
}

// ================= GAME PANEL =================

/**
 * The main game loop and rendering panel. Handles game logic, drawing, and user input.
 */
// ====== UPDATED GAMEPANEL WITH LIVE HIGH SCORE UPDATE ======

class GamePanel extends JPanel implements ActionListener, KeyListener {

    private List<Ball> balls;
    private Basket basket;
    private int score = 0, lives = 3, ballSpeed, numberOfBalls;
    private boolean gameOver = false, paused = false;
    private Random random = new Random();
    private javax.swing.Timer timer;
    private User user = null;

    private Color currentTextColor = Theme.DEFAULT_TEXT;
    private SoundManager sound;

    private JButton pauseButton, restartButton, menuButton;

    public GamePanel(int ballSpeed, int numberOfBalls) {
        this.ballSpeed = Math.max(1, ballSpeed);
        this.numberOfBalls = Math.min(Math.max(1, numberOfBalls), 3);

        sound = new SoundManager();
        sound.playBackgroundMusic();

        setLayout(null);
        setFocusable(true);
        addKeyListener(this);
        setBackground(Theme.DEFAULT_BG);

        int baseSpeed = 10;
        int basketSpeed = baseSpeed + this.ballSpeed * 3 + (this.numberOfBalls - 1) * 6;

        int w = 500, h = 700;
        basket = new Basket(w, h, basketSpeed);

        balls = new ArrayList<>();
        for (int i = 0; i < this.numberOfBalls; i++) {
            balls.add(new Ball(w, h, this.ballSpeed));
        }

        timer = new javax.swing.Timer(20, this);

        pauseButton = styledButton("Pause");
        restartButton = styledButton("Restart");
        menuButton = styledButton("Menu");

        pauseButton.setFocusable(false);
        restartButton.setFocusable(false);
        menuButton.setFocusable(false);

        pauseButton.addActionListener(a -> {
            togglePause();
            pauseButton.setText(paused ? "Resume" : "Pause");
        });
        restartButton.addActionListener(a -> restartGame());
        menuButton.addActionListener(a -> returnToMenu());

        add(pauseButton);
        add(restartButton);
        add(menuButton);

        int margin = 10, btnHeight = 40, btnY = margin, btnSpacing = 8;

        menuButton.setBounds(w - 90 - margin, btnY, 90, btnHeight);
        restartButton.setBounds(menuButton.getX() - 110 - btnSpacing, btnY, 110, btnHeight);
        pauseButton.setBounds(restartButton.getX() - 90 - btnSpacing, btnY, 90, btnHeight);

        addComponentListener(new ComponentAdapter() {
            @Override public void componentResized(ComponentEvent e) {
                int pw = getWidth(), ph = getHeight();
                menuButton.setBounds(pw - 90 - margin, btnY, 90, btnHeight);
                restartButton.setBounds(menuButton.getX() - 110 - btnSpacing, btnY, 110, btnHeight);
                pauseButton.setBounds(restartButton.getX() - 90 - btnSpacing, btnY, 90, btnHeight);

                for (Ball b : balls) b.setPanelSize(pw, ph);
                basket.setPanelSize(pw, ph);
            }
        });

        prepareLevelQueue();
        timer.start();

        addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) { requestFocusInWindow(); }
        });
    }

    private JButton styledButton(String text){
        JButton b = new JButton(text);
        b.setBackground(Theme.DEFAULT_BUTTON);
        b.setForeground(Theme.DEFAULT_TEXT.darker());
        b.setFocusPainted(false);
        b.setBorder(BorderFactory.createLineBorder(Theme.DEFAULT_TEXT, 2));
        return b;
    }

    private void togglePause(){ paused = !paused; }

    public void stopGameMusic() { if (sound != null) sound.stopMusic(); }

    private void saveHighScore() {
        if (user != null && user.username != null && !user.username.startsWith("Guest")) {
            UserDatabase.updateScore(user.username, score);
        }
    }

    private void triggerGameOver(){
        gameOver = true;
        timer.stop();
        saveHighScore();
        SwingUtilities.invokeLater(() -> {
            int opt = JOptionPane.showConfirmDialog(this, "Game Over. Restart?", "Game Over", JOptionPane.YES_NO_OPTION);
            if (opt == JOptionPane.YES_OPTION) restartGame(); else returnToMenu();
        });
    }
    private void checkCollision(){
        for (Ball b : balls) {

            if (b.getBounds().intersects(basket.getBounds())) {

                if (b.isExtraLife) lives++;
                else if (b.isBomb) {
                    lives--;
                    if (lives <= 0) { triggerGameOver(); return; }
                }
                else if (b.isDiamond) basket.activateMagnet(500);
                else score++;

                // ★★★★★ NEW: UPDATE HIGH SCORE LIVE ★★★★★
                if (user != null && score > user.highScore) {
                    user.highScore = score;
                    UserDatabase.updateScore(user.username, score);
                }

                b.resetPosition();
            }
            else if (b.getBounds().y > basket.y + basket.height) {
                lives--;
                b.resetPosition();
                if (lives <= 0) { triggerGameOver(); return; }
            }
        }
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        if (!paused && !gameOver) {
            for (Ball b : balls) {
                b.update();
                if (basket.isMagnetActive()) magnetAttract(b);
            }
            basket.update();
            checkCollision();
            repaint();
        }
    }

    private void magnetAttract(Ball b){
        int cx = b.x + b.width/2, cy = b.y + b.height/2;
        int bx = basket.x + basket.width/2, by = basket.y + basket.height/2;
        int dx = bx - cx, dy = by - cy;

        b.x += dx / 15;
        b.y += dy / 15;
    }

    @Override
    protected void paintComponent(Graphics g){
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g;

        drawThemedBackground(g2, getWidth(), getHeight(), score);

        for (Ball b : balls) b.draw(g2);
        basket.draw(g2);

        drawHUD(g2);
    }

    private void drawThemedBackground(Graphics2D g2, int width, int height, int currentScore) {
        Color topColor, bottomColor;

        if (currentScore >= 30) {
            topColor = Theme.NIGHT_BG_TOP; bottomColor = Theme.NIGHT_BG_BOTTOM; currentTextColor = Theme.NIGHT_TEXT;
            g2.setColor(Theme.NIGHT_MOON); g2.fillOval(width - 100, 50, 60, 60);
            g2.setColor(Theme.NIGHT_STAR);
            for (int i = 0; i < 30; i++) {
                int starX = random.nextInt(width);
                int starY = random.nextInt(height / 2);
                g2.fillRect(starX, starY, 2, 2);
            }
        }
        else if (currentScore >= 20) {
            topColor = Theme.EVENING_BG_TOP; bottomColor = Theme.EVENING_BG_BOTTOM; currentTextColor = Theme.EVENING_TEXT;
            g2.setColor(Theme.EVENING_SUNSET); g2.fillOval(width - 120, 80, 80, 80);
        }
        else if (currentScore >= 10) {
            topColor = Theme.MORNING_BG_TOP; bottomColor = Theme.MORNING_BG_BOTTOM; currentTextColor = Theme.MORNING_TEXT;
            g2.setColor(Theme.MORNING_SUN); g2.fillOval(50, 50, 70, 70);
        }
        else {
            topColor = Theme.DEFAULT_BG; bottomColor = Theme.DEFAULT_BG; currentTextColor = Theme.DEFAULT_TEXT;
        }

        GradientPaint gp = new GradientPaint(0, 0, topColor, 0, height, bottomColor);
        g2.setPaint(gp);
        g2.fillRect(0, 0, width, height);

        setBackground(topColor);
    }

    private void drawHUD(Graphics2D g2){
        g2.setColor(currentTextColor);
        g2.setFont(new Font("SansSerif", Font.BOLD, 18));

        int startY = 30;

        g2.drawString("Score: " + score, 10, startY);

        if (user != null) {
            g2.drawString("Hi-Score: " + user.highScore, 10, startY + 25);
            g2.drawString("Player: " + user.username, 10, getHeight() - 20);
        }

        String heart = "❤️";
        g2.drawString("Lives: " + String.join(" ", Collections.nCopies(lives, heart)), 10, startY + 50);

        if (paused) {
            g2.setColor(new Color(0, 0, 0, 150));
            g2.fillRect(0, 0, getWidth(), getHeight());
            g2.setColor(Color.WHITE);
            g2.setFont(new Font("SansSerif", Font.BOLD, 40));
            String pauseText = "PAUSED";
            int x = (getWidth() - g2.getFontMetrics().stringWidth(pauseText)) / 2;
            int y = getHeight() / 2;
            g2.drawString(pauseText, x, y);
        }

        if (gameOver) {
            g2.setColor(new Color(150, 0, 0, 150));
            g2.fillRect(0, 0, getWidth(), getHeight());
            g2.setColor(Color.WHITE);
            g2.setFont(new Font("SansSerif", Font.BOLD, 50));
            String goText = "GAME OVER!";
            int x = (getWidth() - g2.getFontMetrics().stringWidth(goText)) / 2;
            int y = getHeight() / 2 - 30;
            g2.drawString(goText, x, y);

            g2.setFont(new Font("SansSerif", Font.BOLD, 30));
            String scoreText = "Final Score: " + score;
            x = (getWidth() - g2.getFontMetrics().stringWidth(scoreText)) / 2;
            y = getHeight() / 2 + 20;
            g2.drawString(scoreText, x, y);
        }
    }

    private void prepareLevelQueue() {
        for (int i = 0; i < balls.size(); i++) {
            if ((i + 1) % 5 == 0) setSpecialBall(balls.get(i));
        }
    }

    private void setSpecialBall(Ball b) {
        int chance = random.nextInt(100);
        b.resetPosition();

        if (chance < 15) {
            b.isDiamond = true; b.color = new Color(0, 191, 255);
        } else if (chance < 35) {
            b.isExtraLife = true; b.color = new Color(255, 69, 0);
        } else if (chance < 50) {
            b.isBomb = true; b.color = Color.BLACK;
        }
    }

    private void restartGame() {
        gameOver = false;
        paused = false;
        score = 0;
        lives = 3;

        for (Ball b : balls) b.resetPosition();

        timer.start();
        requestFocusInWindow();
        pauseButton.setText("Pause");

        if (sound != null) sound.playBackgroundMusic();
    }

    private void returnToMenu() {
        timer.stop();
        saveHighScore();
        stopGameMusic();
        Window window = SwingUtilities.getWindowAncestor(this);
        if (window instanceof MainFrame) {
            ((MainFrame) window).showMenuPanel(user);
        }
    }

    public void setUser(User user) { this.user = user; }

    @Override
    public void keyPressed(KeyEvent e) {
        if (!gameOver && !paused) {
            int code = e.getKeyCode();
            if (code == KeyEvent.VK_LEFT || code == KeyEvent.VK_A) basket.moveLeft();
            if (code == KeyEvent.VK_RIGHT || code == KeyEvent.VK_D) basket.moveRight();
        }

        if (e.getKeyCode() == KeyEvent.VK_SPACE) pauseButton.doClick();
    }

    @Override public void keyTyped(KeyEvent e) {}
    @Override public void keyReleased(KeyEvent e) {}
}

// ================= MAIN FRAME =================

/**
 * The main application window (JFrame). Manages panel switching using CardLayout.
 */
class MainFrame extends JFrame {
    private CardLayout cardLayout;
    private JPanel mainPanel;
    private User currentUser;

    // Panel references
    private MenuPanel menuPanel;
    private GamePanel gamePanel;
    private LoginPanel loginPanel;

    /**
     * Initializes the main window properties and panel manager.
     */
    public MainFrame() {
        setTitle("CatchIt!");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(500, 700);
        setMinimumSize(new Dimension(350, 500));
        setLocationRelativeTo(null);

        setResizable(false);  // 🔒 Window resize disabled

        cardLayout = new CardLayout();
        mainPanel = new JPanel(cardLayout);

        setupPanels();

        add(mainPanel);
        setVisible(true);
    }
    /**
     * Sets up the initial Login panel and adds it to the CardLayout.
     */
    private void setupPanels() {
        loginPanel = new LoginPanel(this::handleLoginSuccess);
        mainPanel.add(loginPanel, "LOGIN");

        cardLayout.show(mainPanel, "LOGIN");
    }

    /**
     * Callback method executed upon successful login or guest entry.
     * Initializes the menu panel and switches to it.
     */
    private void handleLoginSuccess(User user) {
        this.currentUser = user;
        if (menuPanel == null) {
            // Menu panel is only created once
            menuPanel = new MenuPanel(this::startGame);
            mainPanel.add(menuPanel, "MENU");
        }
        showMenuPanel(user);
    }

    /**
     * Switches the view back to the Menu Panel.
     * Cleans up the previous game panel if it exists.
     */
    public void showMenuPanel(User user) {
        if (gamePanel != null) {
            gamePanel.stopGameMusic(); // Stop music from the previous game
            mainPanel.remove(gamePanel); // Remove game panel to free resources
            gamePanel = null;
            System.gc();
        }
        currentUser = user;
        cardLayout.show(mainPanel, "MENU");
    }

    /**
     * Creates a new GamePanel with the specified difficulty/balls and switches the view.
     */
    private void startGame(int difficulty, int balls) {
        gamePanel = new GamePanel(difficulty, balls);
        gamePanel.setUser(currentUser); // Pass user data to the game panel
        mainPanel.add(gamePanel, "GAME");
        cardLayout.show(mainPanel, "GAME");
        gamePanel.requestFocusInWindow(); // Give focus to the game panel for keyboard input
    }

    /**
     * Main entry point of the application.
     */
    public static void main(String[] args) {
        // Set the native look and feel for better integration
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        }
        catch (Exception e) {
            // Fallback to default L&F if system L&F is unavailable
        }

        // Ensure Swing components are created and updated on the Event Dispatch Thread (EDT)
        SwingUtilities.invokeLater(MainFrame::new);
    }
}