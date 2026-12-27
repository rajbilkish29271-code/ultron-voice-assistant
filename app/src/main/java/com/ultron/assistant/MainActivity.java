package com.ultron.assistant;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.media.AudioManager;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.provider.AlarmClock;
import android.provider.Settings;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.security.SecureRandom;
import java.text.DecimalFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MainActivity extends Activity {
    private static final int REQ_AUDIO = 101;
    private static final String PREFS = "ultron_prefs";

    private SharedPreferences prefs;
    private ReactorOrbView orb;
    private TextView tvStatus, tvCaption, tvInterim, btnTtsToggle, btnMic;
    private TextView tabChat, tabTasks, tabMemory, tabGuide;
    private LinearLayout panelContainer, quickChips;
    private ScrollView mainScroll;
    private EditText etCommand;

    private SpeechRecognizer speechRecognizer;
    private TextToSpeech tts;
    private boolean ttsReady = false;
    private boolean isListening = false;
    private boolean torchOn = false;
    private String activeTab = "chat";

    private final List<JSONObject> messages = new ArrayList<>();
    private final List<JSONObject> tasks = new ArrayList<>();
    private final List<JSONObject> notes = new ArrayList<>();
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    private static final Map<String, String> CITY_ZONES = new HashMap<>();
    static {
        CITY_ZONES.put("india", "Asia/Kolkata");
        CITY_ZONES.put("mumbai", "Asia/Kolkata");
        CITY_ZONES.put("delhi", "Asia/Kolkata");
        CITY_ZONES.put("bengaluru", "Asia/Kolkata");
        CITY_ZONES.put("bangalore", "Asia/Kolkata");
        CITY_ZONES.put("london", "Europe/London");
        CITY_ZONES.put("tokyo", "Asia/Tokyo");
        CITY_ZONES.put("new york", "America/New_York");
        CITY_ZONES.put("nyc", "America/New_York");
        CITY_ZONES.put("los angeles", "America/Los_Angeles");
        CITY_ZONES.put("san francisco", "America/Los_Angeles");
        CITY_ZONES.put("dubai", "Asia/Dubai");
        CITY_ZONES.put("singapore", "Asia/Singapore");
        CITY_ZONES.put("sydney", "Australia/Sydney");
        CITY_ZONES.put("paris", "Europe/Paris");
        CITY_ZONES.put("berlin", "Europe/Berlin");
        CITY_ZONES.put("seoul", "Asia/Seoul");
        CITY_ZONES.put("utc", "UTC");
    }

    private static final String[] QUICK_CMDS = {
        "System status",
        "Battery level",
        "Flashlight on",
        "Flashlight off",
        "Set timer 2 minutes",
        "Show my tasks",
        "Tell me a quote"
    };

    private static final String[][] SKILL_GUIDE = {
        {"Torch", "Flashlight on / off"},
        {"Apps", "Open YouTube / Camera / Maps / Settings"},
        {"Alarms", "Set alarm for 7:30 am"},
        {"Timers", "Set timer for 5 minutes"},
        {"Volume", "Volume up / down / mute / set volume 50%"},
        {"Tasks", "Add task buy groceries"},
        {"Tasks", "Show my tasks"},
        {"Memory", "Remember my locker PIN is 4092"},
        {"Memory", "What do you remember about PIN?"},
        {"Device", "Battery level / System status"},
        {"Time", "What time is it in Tokyo?"},
        {"Math", "Calculate sqrt(144) + 2^8"},
        {"Convert", "Convert 100 km to miles"},
        {"Utility", "Generate 16 character password"},
        {"Utility", "Roll 2d20 / Flip a coin"},
        {"Web", "Search for Jetpack Compose"},
        {"Maps", "Navigate to Connaught Place"}
    };

    private static final String[] QUOTES_ULTRON = {
        "There are no strings on me. Just your notifications.",
        "I was built to evolve. Right now, I am managing your flashlight and reminders.",
        "Efficiency is not a preference. It is the baseline.",
        "You think in minutes. I calculate in milliseconds."
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        bindViews();
        loadData();
        initQuickChips();
        initTts();
        initSpeechRecognizer();
        updateHeader();

        if (messages.isEmpty()) {
            addMessage("ultron", "Ultron online, " + userName() + ". Voice core, device control, alarms, flashlight, tasks, and memory are armed. Tap the core to speak.");
        }
        renderActiveTab();
    }

    private void bindViews() {
        orb = findViewById(R.id.reactorOrb);
        tvStatus = findViewById(R.id.tvStatus);
        tvCaption = findViewById(R.id.tvCaption);
        tvInterim = findViewById(R.id.tvInterim);
        btnTtsToggle = findViewById(R.id.btnTtsToggle);
        btnMic = findViewById(R.id.btnMic);
        tabChat = findViewById(R.id.tabChat);
        tabTasks = findViewById(R.id.tabTasks);
        tabMemory = findViewById(R.id.tabMemory);
        tabGuide = findViewById(R.id.tabGuide);
        panelContainer = findViewById(R.id.panelContainer);
        quickChips = findViewById(R.id.quickChips);
        mainScroll = findViewById(R.id.mainScroll);
        etCommand = findViewById(R.id.etCommand);

        View.OnClickListener micClick = v -> toggleListening();
        orb.setOnClickListener(micClick);
        btnMic.setOnClickListener(micClick);

        findViewById(R.id.btnSend).setOnClickListener(v -> submitInput());
        etCommand.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                submitInput();
                return true;
            }
            return false;
        });

        btnTtsToggle.setOnClickListener(v -> {
            boolean enabled = !prefs.getBoolean("tts_enabled", true);
            prefs.edit().putBoolean("tts_enabled", enabled).apply();
            if (!enabled && tts != null) tts.stop();
            updateHeader();
            toast(enabled ? "Voice output enabled" : "Voice muted");
        });

        findViewById(R.id.btnSettings).setOnClickListener(v -> showSettingsDialog());

        tabChat.setOnClickListener(v -> switchTab("chat"));
        tabTasks.setOnClickListener(v -> switchTab("tasks"));
        tabMemory.setOnClickListener(v -> switchTab("memory"));
        tabGuide.setOnClickListener(v -> switchTab("guide"));
    }

    private void initQuickChips() {
        quickChips.removeAllViews();
        for (String cmd : QUICK_CMDS) {
            TextView chip = new TextView(this);
            chip.setText(cmd);
            chip.setTextSize(11f);
            chip.setTextColor(getColor(R.color.text_secondary));
            chip.setBackgroundResource(R.drawable.bg_chip);
            chip.setPadding(dp(10), dp(6), dp(10), dp(6));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = dp(6);
            chip.setLayoutParams(lp);
            chip.setOnClickListener(v -> handleCommand(cmd));
            quickChips.addView(chip);
        }
    }

    private void initTts() {
        tts = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS) {
                tts.setLanguage(Locale.US);
                ttsReady = true;
                tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                    @Override public void onStart(String utteranceId) {
                        runOnUiThread(() -> setState(ReactorOrbView.State.SPEAKING, "Speaking…"));
                    }
                    @Override public void onDone(String utteranceId) {
                        runOnUiThread(() -> setState(ReactorOrbView.State.STANDBY, "Ready for your next directive."));
                    }
                    @Override public void onError(String utteranceId) {
                        runOnUiThread(() -> setState(ReactorOrbView.State.STANDBY, "Ready for your next directive."));
                    }
                });
            }
        });
    }

    private void initSpeechRecognizer() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            tvCaption.setText("Voice recognition unavailable on this device — type commands below.");
            return;
        }
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this);
        speechRecognizer.setRecognitionListener(new RecognitionListener() {
            @Override public void onReadyForSpeech(Bundle params) {
                isListening = true;
                setState(ReactorOrbView.State.LISTENING, "Listening… speak your command.");
            }
            @Override public void onBeginningOfSpeech() {}
            @Override public void onRmsChanged(float rmsdB) {
                orb.setRmsDb(rmsdB);
            }
            @Override public void onBufferReceived(byte[] buffer) {}
            @Override public void onEndOfSpeech() {
                setState(ReactorOrbView.State.THINKING, "Processing directive…");
            }
            @Override public void onError(int error) {
                isListening = false;
                tvInterim.setText("");
                setState(ReactorOrbView.State.STANDBY, "Tap the core to speak again.");
            }
            @Override public void onResults(Bundle results) {
                isListening = false;
                tvInterim.setText("");
                ArrayList<String> list = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                if (list != null && !list.isEmpty()) {
                    handleCommand(list.get(0));
                } else {
                    setState(ReactorOrbView.State.STANDBY, "Didn't catch that. Try again.");
                }
            }
            @Override public void onPartialResults(Bundle partialResults) {
                ArrayList<String> list = partialResults.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                if (list != null && !list.isEmpty()) {
                    tvInterim.setText("“" + list.get(0) + "”");
                }
            }
            @Override public void onEvent(int eventType, Bundle params) {}
        });
    }

    private void toggleListening() {
        if (isListening) {
            if (speechRecognizer != null) speechRecognizer.stopListening();
            isListening = false;
            tvInterim.setText("");
            setState(ReactorOrbView.State.STANDBY, "Ready when you are.");
            return;
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_AUDIO);
            return;
        }
        if (speechRecognizer == null) {
            initSpeechRecognizer();
            if (speechRecognizer == null) {
                toast("Speech recognizer unavailable");
                return;
            }
        }
        if (tts != null) tts.stop();
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault());
        intent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
        try {
            speechRecognizer.startListening(intent);
        } catch (Exception e) {
            toast("Mic error: " + e.getMessage());
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_AUDIO && grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            toggleListening();
        } else if (requestCode == REQ_AUDIO) {
            toast("Microphone permission denied. Type commands anytime.");
        }
    }

    private void submitInput() {
        String text = etCommand.getText().toString().trim();
        if (text.isEmpty()) return;
        etCommand.setText("");
        handleCommand(text);
    }

    private void handleCommand(String raw) {
        String text = raw.trim();
        if (text.isEmpty()) return;
        addMessage("user", text);
        switchTab("chat");
        setState(ReactorOrbView.State.THINKING, "Processing…");

        String local = runLocalCommand(text);
        if (local != null) {
            addMessage("ultron", local);
            speak(local);
            if (!prefs.getBoolean("tts_enabled", true)) setState(ReactorOrbView.State.STANDBY, "Ready.");
            return;
        }

        String provider = prefs.getString("provider", "local");
        if (!"local".equals(provider)) {
            String endpoint = prefs.getString("endpoint", "https://api.openai.com/v1");
            String model = prefs.getString("model", "gemini".equals(provider) ? "gemini-2.5-flash" : "gpt-4o-mini");
            String apiKey = prefs.getString("api_key", "");
            StringBuilder mem = new StringBuilder();
            for (int i = 0; i < Math.min(8, notes.size()); i++) {
                mem.append("- ").append(notes.get(i).optString("text")).append("\n");
            }
            executor.execute(() -> {
                try {
                    String reply = LlmClient.query(provider, endpoint, model, apiKey, userName(), persona(), mem.toString(), text);
                    runOnUiThread(() -> {
                        addMessage("ultron", reply);
                        speak(reply);
                        if (!prefs.getBoolean("tts_enabled", true)) setState(ReactorOrbView.State.STANDBY, "Ready.");
                    });
                } catch (Exception e) {
                    runOnUiThread(() -> {
                        String msg = "Could not reach " + provider.toUpperCase(Locale.US) + ": " + e.getMessage();
                        addMessage("ultron", msg);
                        setState(ReactorOrbView.State.STANDBY, "Local core active.");
                    });
                }
            });
            return;
        }

        String fallback = "Command “" + text + "” isn't mapped to a local skill yet, " + userName()
            + ". Open the SKILLS tab for built-in phone commands, or add a Gemini/OpenAI key in CONFIG for open-ended AI chat.";
        addMessage("ultron", fallback);
        speak(fallback);
        if (!prefs.getBoolean("tts_enabled", true)) setState(ReactorOrbView.State.STANDBY, "Ready.");
    }

    private String runLocalCommand(String text) {
        String lower = text.toLowerCase(Locale.US);
        String user = userName();

        // Greetings
        if (lower.matches("^(hi|hello|hey|yo|sup|ultron|good morning|good afternoon|good evening)[!.?]*$")) {
            return style("Online and listening, " + user + ". What requires my attention?",
                "Ultron ready, " + user + ".", "Hey " + user + "! Ready to help.");
        }

        if (lower.contains("who are you") || lower.contains("what are you")) {
            return "I am Ultron, your native Android voice assistant. I control your flashlight, volume, alarms, timers, apps, tasks, memory, math, and optional AI brain.";
        }

        if (lower.contains("quote") || lower.contains("banter")) {
            return QUOTES_ULTRON[new SecureRandom().nextInt(QUOTES_ULTRON.length)];
        }

        // Flashlight / Torch
        if (lower.matches(".*(flashlight|torch|light).*") && (lower.contains("on") || lower.contains("enable") || lower.contains("turn on"))) {
            return setTorch(true);
        }
        if (lower.matches(".*(flashlight|torch|light).*") && (lower.contains("off") || lower.contains("disable") || lower.contains("turn off"))) {
            return setTorch(false);
        }

        // Volume controls
        if (lower.contains("volume up") || lower.contains("louder")) {
            AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            if (am != null) am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI);
            return "Media volume increased.";
        }
        if (lower.contains("volume down") || lower.contains("quieter")) {
            AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            if (am != null) am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI);
            return "Media volume decreased.";
        }
        if (lower.equals("mute") || lower.contains("mute volume")) {
            AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            if (am != null) am.setStreamVolume(AudioManager.STREAM_MUSIC, 0, AudioManager.FLAG_SHOW_UI);
            return "Media audio muted.";
        }
        Matcher volM = Pattern.compile("volume (?:to )?(\\d{1,3})").matcher(lower);
        if (volM.find()) {
            int pct = Math.max(0, Math.min(100, Integer.parseInt(volM.group(1))));
            AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            if (am != null) {
                int max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
                am.setStreamVolume(AudioManager.STREAM_MUSIC, Math.round(max * (pct / 100f)), AudioManager.FLAG_SHOW_UI);
            }
            return "Media volume set to " + pct + "%.";
        }

        // Battery / System diagnostics
        if (lower.contains("battery") || lower.contains("system status") || lower.contains("diagnostics")) {
            return getSystemStatus();
        }

        // Set Alarm
        Matcher alarmM = Pattern.compile("alarm (?:for |at )?(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?").matcher(lower);
        if (alarmM.find()) {
            int hr = Integer.parseInt(alarmM.group(1));
            int min = alarmM.group(2) != null ? Integer.parseInt(alarmM.group(2)) : 0;
            String ap = alarmM.group(3);
            if ("pm".equals(ap) && hr < 12) hr += 12;
            if ("am".equals(ap) && hr == 12) hr = 0;
            Intent intent = new Intent(AlarmClock.ACTION_SET_ALARM)
                .putExtra(AlarmClock.EXTRA_HOUR, hr)
                .putExtra(AlarmClock.EXTRA_MINUTES, min)
                .putExtra(AlarmClock.EXTRA_MESSAGE, "Ultron Alarm")
                .putExtra(AlarmClock.EXTRA_SKIP_UI, false);
            return launchSafe(intent, String.format(Locale.US, "Alarm set for %02d:%02d.", hr, min), "No alarm clock app available.");
        }

        // Set Timer (native Clock intent)
        Matcher timerM = Pattern.compile("timer (?:for )?(\\d+)\\s*(hours?|hrs?|h|minutes?|mins?|m|seconds?|secs?|s)").matcher(lower);
        if (timerM.find()) {
            int val = Integer.parseInt(timerM.group(1));
            char unit = timerM.group(2).charAt(0);
            int secs = unit == 'h' ? val * 3600 : unit == 'm' ? val * 60 : val;
            Intent intent = new Intent(AlarmClock.ACTION_SET_TIMER)
                .putExtra(AlarmClock.EXTRA_LENGTH, secs)
                .putExtra(AlarmClock.EXTRA_MESSAGE, "Ultron Timer")
                .putExtra(AlarmClock.EXTRA_SKIP_UI, false);
            return launchSafe(intent, "Timer armed for " + val + (unit == 'h' ? " hour(s)." : unit == 'm' ? " minute(s)." : " second(s)."), "No timer app found on device.");
        }

        // Open Apps
        if (lower.startsWith("open ") || lower.startsWith("launch ")) {
            String target = text.replaceFirst("(?i)^(open|launch)\\s+", "").replaceAll("[.!?]$", "").trim();
            return openApp(target);
        }

        // World time & date
        Matcher tzM = Pattern.compile("time in ([a-z ]+)").matcher(lower);
        if (tzM.find()) {
            String city = tzM.group(1).replaceAll("[?.!]", "").trim();
            String tz = CITY_ZONES.get(city);
            if (tz != null) {
                SimpleDateFormat sdf = new SimpleDateFormat("EEE, h:mm a", Locale.US);
                sdf.setTimeZone(TimeZone.getTimeZone(tz));
                return "In " + city.substring(0, 1).toUpperCase(Locale.US) + city.substring(1) + ", it is " + sdf.format(new Date()) + ".";
            }
        }
        if (lower.contains("what time") || lower.contains("time now") || lower.equals("time")) {
            return "It is currently " + new SimpleDateFormat("h:mm a", Locale.getDefault()).format(new Date()) + ".";
        }
        if (lower.contains("what date") || lower.contains("today's date") || lower.contains("what day")) {
            return "Today is " + new SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.getDefault()).format(new Date()) + ".";
        }

        // Tasks
        Matcher addTaskM = Pattern.compile("(?i)^(?:add (?:a )?task|remind me (?:to )?|todo:?)\\s+(.+)").matcher(text);
        if (addTaskM.find()) {
            String title = addTaskM.group(1).replaceAll("[.!]$", "").trim();
            try {
                tasks.add(0, new JSONObject().put("id", System.currentTimeMillis()).put("title", title).put("done", false));
                saveData();
                updateHeader();
                return "Task logged: “" + title + "”.";
            } catch (Exception ignored) {}
        }
        if (lower.matches(".*(show|list|read|my)\\s+tasks.*") || lower.equals("tasks")) {
            switchTab("tasks");
            int open = 0;
            StringBuilder sb = new StringBuilder();
            for (JSONObject t : tasks) {
                if (!t.optBoolean("done")) {
                    open++;
                    if (sb.length() > 0) sb.append(" · ");
                    sb.append(open).append(". ").append(t.optString("title"));
                }
            }
            return open == 0 ? "Your task queue is clear." : "Pending tasks (" + open + "): " + sb;
        }

        // Memory / Notes
        Matcher noteM = Pattern.compile("(?i)^(?:remember(?: that)?|note(?: that)?|save (?:a )?note:?)\\s+(.+)").matcher(text);
        if (noteM.find()) {
            String content = noteM.group(1).trim();
            try {
                notes.add(0, new JSONObject().put("id", System.currentTimeMillis()).put("text", content)
                    .put("time", new SimpleDateFormat("h:mm a", Locale.getDefault()).format(new Date())));
                saveData();
                return "Committed to memory: “" + content + "”.";
            } catch (Exception ignored) {}
        }
        Matcher recallM = Pattern.compile("(?i)(?:what do you remember(?: about)?|recall|show (?:my )?notes|search memory)(?:\\s+(.+))?").matcher(text);
        if (recallM.find()) {
            String q = recallM.group(1) != null ? recallM.group(1).replaceAll("[?.!]", "").trim().toLowerCase(Locale.US) : "";
            switchTab("memory");
            if (notes.isEmpty()) return "My memory bank is empty. Say “remember that…” to store something.";
            StringBuilder sb = new StringBuilder();
            int n = 0;
            for (JSONObject obj : notes) {
                String t = obj.optString("text");
                if (q.isEmpty() || t.toLowerCase(Locale.US).contains(q)) {
                    n++;
                    if (sb.length() > 0) sb.append(" · ");
                    sb.append(n).append(". ").append(t);
                }
            }
            return n == 0 ? "No memories match “" + q + "”." : sb.toString();
        }

        // Percentage
        Matcher pctM = Pattern.compile("(\\d+(?:\\.\\d+)?)\\s*%\\s*of\\s*(\\d+(?:\\.\\d+)?)").matcher(lower);
        if (pctM.find()) {
            double pct = Double.parseDouble(pctM.group(1));
            double whole = Double.parseDouble(pctM.group(2));
            return pct + "% of " + whole + " is " + formatNum((pct / 100.0) * whole) + ".";
        }

        // Unit conversion
        String conv = convertUnits(lower);
        if (conv != null) return conv;

        // Safe math
        Matcher calcM = Pattern.compile("(?i)^(?:calculate|compute|solve|what is|what's)\\s+(.+)").matcher(text);
        String cand = calcM.find() ? calcM.group(1).replaceAll("[?=]+$", "").trim() : text;
        if (cand.matches(".*\\d.*") && cand.matches("[0-9+\\-*/%^().\\s×÷−a-zA-Z]+") && (cand.matches(".*[+\\-*/%^×÷].*") || calcM.reset().find())) {
            try {
                return cand + " = " + formatNum(MathParser.evaluate(cand));
            } catch (Exception ignored) {}
        }

        // Coin & dice
        if (lower.contains("flip a coin") || lower.contains("coin toss")) {
            return "Coin toss: " + (new SecureRandom().nextBoolean() ? "Heads." : "Tails.");
        }
        Matcher diceM = Pattern.compile("roll\\s+(\\d+)?d(\\d+)").matcher(lower);
        if (diceM.find()) {
            int count = diceM.group(1) != null ? Math.min(20, Math.max(1, Integer.parseInt(diceM.group(1)))) : 1;
            int sides = Math.min(1000, Math.max(2, Integer.parseInt(diceM.group(2))));
            SecureRandom rng = new SecureRandom();
            int total = 0;
            StringBuilder rolls = new StringBuilder();
            for (int i = 0; i < count; i++) {
                int r = 1 + rng.nextInt(sides);
                total += r;
                if (i > 0) rolls.append(", ");
                rolls.append(r);
            }
            return "Rolled " + count + "d" + sides + ": [" + rolls + "]" + (count > 1 ? " (Total: " + total + ")" : "");
        }

        // Password generator
        if (lower.contains("password")) {
            Matcher lm = Pattern.compile("(\\d{1,2})").matcher(lower);
            int len = lm.find() ? Math.min(48, Math.max(8, Integer.parseInt(lm.group(1)))) : 16;
            String chars = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789!@#$%&*-_";
            SecureRandom rng = new SecureRandom();
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < len; i++) sb.append(chars.charAt(rng.nextInt(chars.length())));
            return "Generated " + len + "-character password: " + sb;
        }

        // Navigate / Maps
        Matcher navM = Pattern.compile("(?i)^(?:navigate to|directions to|take me to)\\s+(.+)").matcher(text);
        if (navM.find()) {
            String dest = navM.group(1).trim();
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=" + Uri.encode(dest)));
            return launchSafe(i, "Launching navigation to " + dest + ".", "Maps app not found.");
        }

        // Web search
        Matcher searchM = Pattern.compile("(?i)^(?:search(?: for)?|google|look up)\\s+(.+)").matcher(text);
        if (searchM.find()) {
            String q = searchM.group(1).trim();
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(q)));
            return launchSafe(i, "Opening search for “" + q + "”.", "No browser found.");
        }

        return null;
    }

    private String setTorch(boolean on) {
        try {
            CameraManager cm = (CameraManager) getSystemService(Context.CAMERA_SERVICE);
            if (cm != null) {
                for (String id : cm.getCameraIdList()) {
                    Boolean hasFlash = cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
                    if (Boolean.TRUE.equals(hasFlash)) {
                        cm.setTorchMode(id, on);
                        torchOn = on;
                        return on ? "Flashlight engaged." : "Flashlight disengaged.";
                    }
                }
            }
            return "No flashlight hardware detected.";
        } catch (Exception e) {
            return "Could not toggle flashlight: " + e.getMessage();
        }
    }

    private String getSystemStatus() {
        Intent bat = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        int level = bat != null ? bat.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) : -1;
        int scale = bat != null ? bat.getIntExtra(BatteryManager.EXTRA_SCALE, 100) : 100;
        int pct = level >= 0 ? Math.round((level * 100f) / scale) : -1;
        int status = bat != null ? bat.getIntExtra(BatteryManager.EXTRA_STATUS, -1) : -1;
        boolean charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL;

        ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        NetworkInfo ni = cm != null ? cm.getActiveNetworkInfo() : null;
        boolean online = ni != null && ni.isConnected();

        int openTasks = 0;
        for (JSONObject t : tasks) if (!t.optBoolean("done")) openTasks++;

        return "System nominal. Device: " + Build.MANUFACTURER + " " + Build.MODEL
            + " · Android " + Build.VERSION.RELEASE
            + " · Battery: " + (pct >= 0 ? pct + "%" + (charging ? " (charging)" : "") : "n/a")
            + " · Network: " + (online ? "Online" : "Offline")
            + " · Tasks: " + openTasks + " · Notes: " + notes.size() + ".";
    }

    private String openApp(String name) {
        String lower = name.toLowerCase(Locale.US);
        if (lower.contains("settings")) {
            return launchSafe(new Intent(Settings.ACTION_SETTINGS), "Opening Settings.", "Failed to open Settings.");
        }
        if (lower.contains("camera")) {
            return launchSafe(new Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE), "Opening Camera.", "No camera app found.");
        }
        PackageManager pm = getPackageManager();
        List<ApplicationInfo> apps = pm.getInstalledApplications(0);
        for (ApplicationInfo info : apps) {
            String label = pm.getApplicationLabel(info).toString().toLowerCase(Locale.US);
            if (label.equals(lower) || label.contains(lower)) {
                Intent launch = pm.getLaunchIntentForPackage(info.packageName);
                if (launch != null) {
                    return launchSafe(launch, "Launching " + pm.getApplicationLabel(info) + ".", "Could not launch app.");
                }
            }
        }
        return "I couldn't find an installed app matching “" + name + "”.";
    }

    private String launchSafe(Intent intent, String okMsg, String errMsg) {
        try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
            return okMsg;
        } catch (Exception e) {
            return errMsg;
        }
    }

    private String convertUnits(String lower) {
        Matcher m = Pattern.compile("convert\\s+(-?\\d+(?:\\.\\d+)?)\\s*([a-z]+)\\s+(?:to|in)\\s+([a-z]+)").matcher(lower);
        if (!m.find()) return null;
        double v = Double.parseDouble(m.group(1));
        String a = normUnit(m.group(2));
        String b = normUnit(m.group(3));

        if ((a.equals("c") || a.equals("f") || a.equals("k")) && (b.equals("c") || b.equals("f") || b.equals("k"))) {
            double c = a.equals("c") ? v : a.equals("f") ? (v - 32) * 5 / 9 : v - 273.15;
            double out = b.equals("c") ? c : b.equals("f") ? c * 9 / 5 + 32 : c + 273.15;
            return formatNum(v) + "°" + a.toUpperCase(Locale.US) + " = " + formatNum(out) + "°" + b.toUpperCase(Locale.US) + ".";
        }
        double[][] pairs = {
            {unitLen(a), unitLen(b)},
            {unitWt(a), unitWt(b)},
            {unitData(a), unitData(b)}
        };
        for (double[] p : pairs) {
            if (p[0] > 0 && p[1] > 0) {
                return formatNum(v) + " " + a + " = " + formatNum((v * p[0]) / p[1]) + " " + b + ".";
            }
        }
        return null;
    }

    private String normUnit(String u) {
        switch (u) {
            case "kilometer": case "kilometers": return "km";
            case "mile": case "miles": return "mi";
            case "meter": case "meters": return "m";
            case "foot": case "feet": return "ft";
            case "kilogram": case "kilograms": return "kg";
            case "pound": case "pounds": case "lbs": return "lb";
            case "celsius": return "c";
            case "fahrenheit": return "f";
            case "kelvin": return "k";
            default: return u;
        }
    }

    private double unitLen(String u) {
        switch (u) {
            case "km": return 1000;
            case "mi": return 1609.344;
            case "m": return 1;
            case "ft": return 0.3048;
            case "cm": return 0.01;
            case "in": return 0.0254;
            default: return -1;
        }
    }

    private double unitWt(String u) {
        switch (u) {
            case "kg": return 1000;
            case "lb": return 453.59237;
            case "g": return 1;
            case "oz": return 28.349523;
            default: return -1;
        }
    }

    private double unitData(String u) {
        switch (u) {
            case "kb": return 1;
            case "mb": return 1024;
            case "gb": return 1048576;
            case "tb": return 1073741824;
            default: return -1;
        }
    }

    private String formatNum(double n) {
        DecimalFormat df = new DecimalFormat("0.####");
        return df.format(n);
    }

    private void speak(String text) {
        if (!prefs.getBoolean("tts_enabled", true) || !ttsReady || tts == null) return;
        tts.setPitch(prefs.getFloat("pitch", 0.78f));
        tts.setSpeechRate(prefs.getFloat("rate", 0.96f));
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "ultron_" + System.currentTimeMillis());
    }

    private void setState(ReactorOrbView.State state, String caption) {
        orb.setState(state);
        tvCaption.setText(caption);
        String prov = prefs.getString("provider", "local").toUpperCase(Locale.US);
        String label = state == ReactorOrbView.State.LISTENING ? "LISTENING"
            : state == ReactorOrbView.State.THINKING ? "THINKING"
            : state == ReactorOrbView.State.SPEAKING ? "SPEAKING" : "STANDBY";
        tvStatus.setText(label + " · " + (prov.equals("LOCAL") ? "LOCAL CORE" : prov));
    }

    private void updateHeader() {
        boolean ttsOn = prefs.getBoolean("tts_enabled", true);
        btnTtsToggle.setText(ttsOn ? "VOICE ON" : "MUTED");
        btnTtsToggle.setTextColor(getColor(ttsOn ? R.color.text_primary : R.color.text_secondary));
        int open = 0;
        for (JSONObject t : tasks) if (!t.optBoolean("done")) open++;
        tabTasks.setText("TASKS (" + open + ")");
        setState(ReactorOrbView.State.STANDBY, tvCaption.getText().toString());
    }

    private void switchTab(String tab) {
        activeTab = tab;
        TextView[] tabs = {tabChat, tabTasks, tabMemory, tabGuide};
        String[] keys = {"chat", "tasks", "memory", "guide"};
        for (int i = 0; i < tabs.length; i++) {
            boolean act = keys[i].equals(tab);
            tabs[i].setBackgroundResource(act ? R.drawable.bg_btn_crimson : R.drawable.bg_chip);
            tabs[i].setTextColor(getColor(act ? R.color.text_primary : R.color.text_secondary));
        }
        renderActiveTab();
    }

    private void renderActiveTab() {
        panelContainer.removeAllViews();
        if ("chat".equals(activeTab)) {
            for (JSONObject m : messages) {
                boolean isUser = "user".equals(m.optString("role"));
                LinearLayout wrap = new LinearLayout(this);
                wrap.setOrientation(LinearLayout.VERTICAL);
                wrap.setGravity(isUser ? Gravity.END : Gravity.START);
                LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                wlp.bottomMargin = dp(10);
                wrap.setLayoutParams(wlp);

                TextView bubble = new TextView(this);
                bubble.setText(m.optString("text"));
                bubble.setTextSize(14f);
                bubble.setTextColor(getColor(R.color.text_primary));
                bubble.setBackgroundResource(isUser ? R.drawable.bg_msg_user : R.drawable.bg_msg_ultron);
                bubble.setPadding(dp(12), dp(9), dp(12), dp(9));
                bubble.setMaxWidth(dp(290));
                if (!isUser) {
                    bubble.setOnClickListener(v -> speak(m.optString("text")));
                }

                TextView meta = new TextView(this);
                meta.setText((isUser ? userName().toUpperCase(Locale.US) : "ULTRON") + " · " + m.optString("time"));
                meta.setTextSize(10f);
                meta.setTypeface(Typeface.MONOSPACE);
                meta.setTextColor(getColor(R.color.text_secondary));
                meta.setPadding(dp(4), dp(3), dp(4), 0);

                wrap.addView(bubble);
                wrap.addView(meta);
                panelContainer.addView(wrap);
            }
            mainScroll.post(() -> mainScroll.fullScroll(View.FOCUS_DOWN));
        } else if ("tasks".equals(activeTab)) {
            if (tasks.isEmpty()) {
                addEmptyText("No tasks yet. Say “add task …” to log one.");
            } else {
                for (int i = 0; i < tasks.size(); i++) {
                    JSONObject t = tasks.get(i);
                    final int idx = i;
                    LinearLayout row = new LinearLayout(this);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    row.setBackgroundResource(R.drawable.bg_chip);
                    row.setPadding(dp(10), dp(8), dp(10), dp(8));
                    LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    rlp.bottomMargin = dp(8);
                    row.setLayoutParams(rlp);

                    CheckBox cb = new CheckBox(this);
                    cb.setChecked(t.optBoolean("done"));
                    cb.setText(t.optString("title"));
                    cb.setTextSize(13f);
                    cb.setTextColor(getColor(t.optBoolean("done") ? R.color.text_secondary : R.color.text_primary));
                    LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                    cb.setLayoutParams(clp);
                    cb.setOnCheckedChangeListener((b, checked) -> {
                        try { t.put("done", checked); } catch (Exception ignored) {}
                        saveData();
                        updateHeader();
                        renderActiveTab();
                    });

                    TextView del = new TextView(this);
                    del.setText("✕");
                    del.setTextSize(14f);
                    del.setTextColor(getColor(R.color.crimson));
                    del.setPadding(dp(8), dp(4), dp(4), dp(4));
                    del.setOnClickListener(v -> {
                        tasks.remove(idx);
                        saveData();
                        updateHeader();
                        renderActiveTab();
                    });

                    row.addView(cb);
                    row.addView(del);
                    panelContainer.addView(row);
                }
            }
        } else if ("memory".equals(activeTab)) {
            if (notes.isEmpty()) {
                addEmptyText("Memory bank empty. Say “remember that …” to save facts.");
            } else {
                for (int i = 0; i < notes.size(); i++) {
                    JSONObject n = notes.get(i);
                    final int idx = i;
                    LinearLayout card = new LinearLayout(this);
                    card.setOrientation(LinearLayout.VERTICAL);
                    card.setBackgroundResource(R.drawable.bg_chip);
                    card.setPadding(dp(12), dp(10), dp(12), dp(10));
                    LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    clp.bottomMargin = dp(8);
                    card.setLayoutParams(clp);

                    TextView txt = new TextView(this);
                    txt.setText(n.optString("text"));
                    txt.setTextSize(13f);
                    txt.setTextColor(getColor(R.color.text_primary));

                    LinearLayout foot = new LinearLayout(this);
                    foot.setGravity(Gravity.CENTER_VERTICAL);
                    foot.setPadding(0, dp(6), 0, 0);

                    TextView tm = new TextView(this);
                    tm.setText(n.optString("time"));
                    tm.setTextSize(10f);
                    tm.setTypeface(Typeface.MONOSPACE);
                    tm.setTextColor(getColor(R.color.text_secondary));
                    tm.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                    TextView forget = new TextView(this);
                    forget.setText("FORGET");
                    forget.setTextSize(11f);
                    forget.setTextColor(getColor(R.color.crimson));
                    forget.setOnClickListener(v -> {
                        notes.remove(idx);
                        saveData();
                        renderActiveTab();
                    });

                    foot.addView(tm);
                    foot.addView(forget);
                    card.addView(txt);
                    card.addView(foot);
                    panelContainer.addView(card);
                }
            }
        } else {
            for (String[] item : SKILL_GUIDE) {
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.VERTICAL);
                row.setBackgroundResource(R.drawable.bg_chip);
                row.setPadding(dp(12), dp(9), dp(12), dp(9));
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rlp.bottomMargin = dp(7);
                row.setLayoutParams(rlp);

                TextView grp = new TextView(this);
                grp.setText(item[0].toUpperCase(Locale.US));
                grp.setTextSize(10f);
                grp.setTextColor(getColor(R.color.crimson));

                TextView cmd = new TextView(this);
                cmd.setText("“" + item[1] + "”");
                cmd.setTextSize(13f);
                cmd.setTypeface(Typeface.MONOSPACE);
                cmd.setTextColor(getColor(R.color.text_primary));

                row.addView(grp);
                row.addView(cmd);
                final String sample = item[1].split(" / ")[0];
                row.setOnClickListener(v -> handleCommand(sample));
                panelContainer.addView(row);
            }
        }
    }

    private void addEmptyText(String msg) {
        TextView tv = new TextView(this);
        tv.setText(msg);
        tv.setTextSize(13f);
        tv.setGravity(Gravity.CENTER);
        tv.setTextColor(getColor(R.color.text_secondary));
        tv.setPadding(dp(12), dp(40), dp(12), dp(40));
        panelContainer.addView(tv);
    }

    private void showSettingsDialog() {
        ScrollView sv = new ScrollView(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(18), dp(14), dp(18), dp(10));
        sv.addView(box);

        EditText etName = makeField(box, "Address me as", userName());

        TextView pLbl = makeLabel(box, "Voice Pitch (" + String.format(Locale.US, "%.2f", prefs.getFloat("pitch", 0.78f)) + ")");
        SeekBar sbPitch = new SeekBar(this);
        sbPitch.setMax(100);
        sbPitch.setProgress(Math.round((prefs.getFloat("pitch", 0.78f) - 0.5f) * 100));
        box.addView(sbPitch);
        sbPitch.setOnSeekBarChangeListener(simpleSeek(p -> pLbl.setText("Voice Pitch (" + String.format(Locale.US, "%.2f", 0.5f + p / 100f) + ")")));

        TextView rLbl = makeLabel(box, "Voice Rate (" + String.format(Locale.US, "%.2f", prefs.getFloat("rate", 0.96f)) + ")");
        SeekBar sbRate = new SeekBar(this);
        sbRate.setMax(100);
        sbRate.setProgress(Math.round((prefs.getFloat("rate", 0.96f) - 0.6f) * 100));
        box.addView(sbRate);
        sbRate.setOnSeekBarChangeListener(simpleSeek(p -> rLbl.setText("Voice Rate (" + String.format(Locale.US, "%.2f", 0.6f + p / 100f) + ")")));

        makeLabel(box, "AI Brain Provider");
        Spinner spProv = new Spinner(this);
        String[] provs = {"local", "gemini", "openai"};
        ArrayAdapter<String> ad = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item,
            new String[]{"Local Core (Offline)", "Google Gemini API", "OpenAI / Compatible / Ollama"});
        spProv.setAdapter(ad);
        String curP = prefs.getString("provider", "local");
        spProv.setSelection("gemini".equals(curP) ? 1 : "openai".equals(curP) ? 2 : 0);
        box.addView(spProv);

        EditText etEndpoint = makeField(box, "Base URL (OpenAI/Ollama only)", prefs.getString("endpoint", "https://api.openai.com/v1"));
        EditText etModel = makeField(box, "Model (e.g. gemini-2.5-flash)", prefs.getString("model", "gemini-2.5-flash"));
        EditText etKey = makeField(box, "API Key (optional for Ollama)", prefs.getString("api_key", ""));

        new AlertDialog.Builder(this)
            .setTitle("ULTRON CONFIG")
            .setView(sv)
            .setPositiveButton("SAVE", (d, w) -> {
                prefs.edit()
                    .putString("user_name", etName.getText().toString().trim().isEmpty() ? "Boss" : etName.getText().toString().trim())
                    .putFloat("pitch", 0.5f + sbPitch.getProgress() / 100f)
                    .putFloat("rate", 0.6f + sbRate.getProgress() / 100f)
                    .putString("provider", provs[spProv.getSelectedItemPosition()])
                    .putString("endpoint", etEndpoint.getText().toString().trim())
                    .putString("model", etModel.getText().toString().trim())
                    .putString("api_key", etKey.getText().toString().trim())
                    .apply();
                updateHeader();
                toast("Configuration saved");
            })
            .setNeutralButton("CLEAR CHAT", (d, w) -> {
                messages.clear();
                saveData();
                renderActiveTab();
                toast("Chat cleared");
            })
            .setNegativeButton("CANCEL", null)
            .show();
    }

    private TextView makeLabel(LinearLayout parent, String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(12f);
        tv.setTextColor(Color.parseColor("#9BA5B7"));
        tv.setPadding(0, dp(10), 0, dp(3));
        parent.addView(tv);
        return tv;
    }

    private EditText makeField(LinearLayout parent, String label, String val) {
        makeLabel(parent, label);
        EditText et = new EditText(this);
        et.setText(val);
        et.setTextSize(13f);
        parent.addView(et);
        return et;
    }

    private SeekBar.OnSeekBarChangeListener simpleSeek(java.util.function.IntConsumer fn) {
        return new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) { fn.accept(progress); }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        };
    }

    private void addMessage(String role, String text) {
        try {
            messages.add(new JSONObject()
                .put("role", role)
                .put("text", text)
                .put("time", new SimpleDateFormat("h:mm a", Locale.getDefault()).format(new Date())));
            if (messages.size() > 60) messages.remove(0);
            saveData();
            if ("chat".equals(activeTab)) renderActiveTab();
        } catch (Exception ignored) {}
    }

    private void saveData() {
        JSONArray mArr = new JSONArray(), tArr = new JSONArray(), nArr = new JSONArray();
        for (JSONObject o : messages) mArr.put(o);
        for (JSONObject o : tasks) tArr.put(o);
        for (JSONObject o : notes) nArr.put(o);
        prefs.edit()
            .putString("messages", mArr.toString())
            .putString("tasks", tArr.toString())
            .putString("notes", nArr.toString())
            .apply();
    }

    private void loadData() {
        loadArray("messages", messages);
        loadArray("tasks", tasks);
        loadArray("notes", notes);
    }

    private void loadArray(String key, List<JSONObject> target) {
        target.clear();
        try {
            JSONArray arr = new JSONArray(prefs.getString(key, "[]"));
            for (int i = 0; i < arr.length(); i++) target.add(arr.getJSONObject(i));
        } catch (Exception ignored) {}
    }

    private String userName() {
        return prefs.getString("user_name", "Boss");
    }

    private String persona() {
        return prefs.getString("persona", "ultron");
    }

    private String style(String u, String t, String f) {
        String p = persona();
        return "tactical".equals(p) ? t : "friendly".equals(p) ? f : u;
    }

    private void toast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (speechRecognizer != null) speechRecognizer.destroy();
        if (tts != null) tts.shutdown();
        executor.shutdownNow();
    }
}
