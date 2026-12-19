package com.virtixstudio.kruxai.adapters;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.MotionEvent;
import android.view.animation.OvershootInterpolator;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Space;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.virtixstudio.kruxai.R;
import com.virtixstudio.kruxai.models.ChatMessage;
import com.virtixstudio.kruxai.utils.FileUtils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import io.noties.markwon.Markwon;
import io.noties.markwon.ext.tables.TablePlugin;
import io.noties.markwon.AbstractMarkwonPlugin;
import io.noties.markwon.core.MarkwonTheme;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.widget.HorizontalScrollView;
import android.widget.TableLayout;
import android.widget.TableRow;

public class ChatAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    private static final int VIEW_TYPE_USER = 1;
    private static final int VIEW_TYPE_AI = 2;

    private final List<ChatMessage> messageList;
    private final OnSpeechRequestedListener speechListener;
    private final OnFeedbackRequestedListener feedbackListener;
    private final OnUserActionListener userActionListener;

    private final Map<String, String> feedbackStates = new HashMap<>();
    /** Messages dont l'utilisateur a déplié le détail de la réflexion (replié par défaut, comme une ligne discrète). */
    private final java.util.Set<Object> expandedReasoning =
            java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());

    private static final String PAYLOAD_STATUS = "status";
    private String activeStatusMessageId = null;
    private String activeStatusText = null;

    private Markwon markwon;
    private java.util.List<com.virtixstudio.kruxai.models.SearchResult> citationSources = java.util.Collections.emptyList();
    private Context adapterContext;
    private int accentColor = Color.parseColor("#A855F7");
    private int secondaryTextColor = Color.parseColor("#B9AFCB");
    private int codeBackgroundColor = Color.parseColor("#171126");
    private int codeTextColor = Color.parseColor("#78B7FF");
    private int codeBorderColor = Color.parseColor("#43245E");
    private int userBubbleColor = Color.parseColor("#120B24");
        private int userTextColor = Color.parseColor("#FAF7FF");
        private int aiBubbleColor = Color.TRANSPARENT;
        private int aiTextColor = Color.parseColor("#FAF7FF");
        private float bubbleRadius = 12f;
        private float messageTextSize = 14f;
        private String messageFont = "sans-serif";

    public interface OnSpeechRequestedListener {
        void onSpeakRequested(String text);
    }

    public interface OnFeedbackRequestedListener {
        void onFeedbackRequested(ChatMessage message, String type);
    }

    /** Appelé quand l'utilisateur touche « Réessayer » sur un message resté hors réseau. */
    public interface OnWaitingRetryListener { void onRetryNow(ChatMessage message); }

    private OnWaitingRetryListener waitingRetryListener;

    /** Appelé quand l'utilisateur touche « Continuer » sur une réponse qu'il a arrêtée. */
    public interface OnContinueListener { void onContinue(ChatMessage message); }

    private OnContinueListener continueListener;

    public void setContinueListener(OnContinueListener l) { this.continueListener = l; }

    public void setWaitingRetryListener(OnWaitingRetryListener l) { this.waitingRetryListener = l; }

    public interface OnUserActionListener {
        void onEditRequested(ChatMessage message);
        void onCopyRequested(ChatMessage message);
        void onRetryRequested(ChatMessage message);
                void onUserMessageLongPressed(View anchor, ChatMessage message);
    }

    public ChatAdapter(
            List<ChatMessage> messageList,
            OnSpeechRequestedListener speechListener,
            OnFeedbackRequestedListener feedbackListener,
            OnUserActionListener userActionListener
    ) {
        this.messageList = messageList;
        this.speechListener = speechListener;
        this.feedbackListener = feedbackListener;
        this.userActionListener = userActionListener;
    }

    /** Accent (langue des blocs de code, liens) et texte secondaire, issus du thème. */
    public void setAccentColors(int accent, int secondaryText) {
        this.accentColor = accent;
        this.secondaryTextColor = secondaryText;
    }

        public void applyTheme(
                        int userBubbleColor,
                        int userTextColor,
                            int aiBubbleColor,
                            int aiTextColor,
                        float bubbleRadius,
                            float messageTextSize,
                            String messageFont
        ) {
                this.userBubbleColor = userBubbleColor;
                this.userTextColor = userTextColor;
                this.aiBubbleColor = aiBubbleColor;
                this.aiTextColor = aiTextColor;
                this.bubbleRadius = bubbleRadius;
                this.messageTextSize = messageTextSize;
                this.messageFont = messageFont;
                notifyDataSetChanged();
        }

    @Override
    public int getItemViewType(int position) {
        return messageList.get(position).isUser()
                ? VIEW_TYPE_USER
                : VIEW_TYPE_AI;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType
    ) {
        Context context = parent.getContext();

        if (markwon == null) {
            markwon = Markwon.builder(context)
                .usePlugin(TablePlugin.create(context))
                .usePlugin(new AbstractMarkwonPlugin() {
                    @Override
                    public void configureConfiguration(@NonNull io.noties.markwon.MarkwonConfiguration.Builder builder) {
                        // les liens de la réponse s'ouvrent dans le navigateur intégré
                        builder.linkResolver((view, link) -> {
                            if (link != null && (link.startsWith("http://") || link.startsWith("https://"))) {
                                com.virtixstudio.kruxai.ui.LinkOpener.open(view.getContext(), link);
                            } else if (link != null) {
                                try {
                                    android.content.Intent it = new android.content.Intent(
                                            android.content.Intent.ACTION_VIEW, android.net.Uri.parse(link));
                                    view.getContext().startActivity(it);
                                } catch (Exception ignored) { }
                            }
                        });
                    }
                    @Override
                    public void configureTheme(@NonNull MarkwonTheme.Builder builder) {
                        builder.codeBlockBackgroundColor(codeBackgroundColor)
                               .codeBlockTextColor(codeTextColor)
                               .codeBackgroundColor(codeBackgroundColor)
                               .codeTextColor(codeTextColor)
                               .blockQuoteColor(accentColor)
                               .linkColor(accentColor);
                    }
                })
                .build();
        }

        if (viewType == VIEW_TYPE_USER) {
            View view = LayoutInflater.from(context)
                    .inflate(R.layout.item_chat_user, parent, false);

            return new UserViewHolder(view);
        }

        View view = LayoutInflater.from(context)
                .inflate(R.layout.item_chat_ai, parent, false);

        return new AiViewHolder(view);
    }

    @Override
    public void onBindViewHolder(
            @NonNull RecyclerView.ViewHolder holder,
            int position
    ) {
        ChatMessage message = messageList.get(position);

        if (holder instanceof UserViewHolder) {

            UserViewHolder userHolder = (UserViewHolder) holder;

            String rawText = message.getText();
            String shownText = com.virtixstudio.kruxai.utils.ChatImages.strip(rawText);
            userHolder.tvMessage.setText(shownText == null ? "" : shownText);
            bindUserImages(userHolder, com.virtixstudio.kruxai.utils.ChatImages.ids(rawText));
            userHolder.tvMessage.setTextColor(userTextColor);
            userHolder.tvMessage.setTextSize(messageTextSize);
            userHolder.tvMessage.setTypeface(Typeface.create(messageFont, Typeface.NORMAL));
            GradientDrawable bubble = new GradientDrawable();
            bubble.setColor(userBubbleColor);
            bubble.setCornerRadius(bubbleRadius);
            userHolder.tvMessage.setBackground(bubble);

                        userHolder.tvMessage.setOnLongClickListener(v -> {
                                if (userActionListener != null) {
                                        userActionListener.onUserMessageLongPressed(v, message);
                                }
                                return true;
                        });

            return;
        }

        AiViewHolder aiHolder = (AiViewHolder) holder;
        Context context = aiHolder.itemView.getContext();

        // Icônes d'action et titre des sources : couleurs du thème (sinon elles restent violettes en thème Blanc).
        android.content.res.ColorStateList sec = android.content.res.ColorStateList.valueOf(secondaryTextColor);
        aiHolder.btnCopy.setImageTintList(sec);
        aiHolder.btnShare.setImageTintList(sec);
        aiHolder.btnDownload.setImageTintList(sec);
        aiHolder.btnSpeak.setImageTintList(sec);
        aiHolder.btnFeedbackPositive.setImageTintList(sec);
        aiHolder.btnFeedbackNegative.setImageTintList(sec);
        TextView srcLabel = aiHolder.itemView.findViewById(R.id.tvSourcesLabel);
        if (srcLabel != null) srcLabel.setTextColor(aiTextColor);

        citationSources = message.getSources() == null
                ? java.util.Collections.emptyList() : message.getSources();
        writing = message.isStreaming(); // copier, partager, etc. : seulement quand Krux a fini d'écrire
        renderMessage(
                aiHolder,
                com.virtixstudio.kruxai.utils.FileDelivery.stripForDisplay(message.getText())
        );
        final String plainForActions = com.virtixstudio.kruxai.utils.LinkButtons.toPlain(
                com.virtixstudio.kruxai.utils.FileDelivery.stripForDisplay(message.getText()));
        com.virtixstudio.kruxai.ui.MessageActions.attach(aiHolder.messageContainer, plainForActions);
        for (int c = 0; c < aiHolder.messageContainer.getChildCount(); c++) {
            View child = aiHolder.messageContainer.getChildAt(c);
            if (child instanceof TextView && !(child instanceof android.widget.Button)
                    && !child.hasOnClickListeners()) {
                com.virtixstudio.kruxai.ui.MessageActions.attach(child, plainForActions);
            }
        }
        LinearLayout filesHost = aiHolder.itemView.findViewById(R.id.layoutFiles);
        if (filesHost != null) {
            com.virtixstudio.kruxai.ui.DeliveredFileCards.fill(filesHost,
                    com.virtixstudio.kruxai.utils.FileDelivery.parse(message.getText()), !message.isStreaming());
            java.util.List<com.virtixstudio.kruxai.utils.ImageGallery.Hit> pics =
                    com.virtixstudio.kruxai.utils.ImageGallery.parse(message.getText());
            if (!pics.isEmpty()) com.virtixstudio.kruxai.ui.ImageGalleryView.append(filesHost, pics);
        }

        setupKruxAnswerStatus(aiHolder, message);

        setupSources(aiHolder, context, message);
        setupReasoning(aiHolder, message);
        setupActions(aiHolder, context, message);
        setupFeedback(aiHolder, message);
    }

    public void setKruxAnswerStatus(
            String messageId,
            String status
    ) {
        String previous = activeStatusMessageId;
        activeStatusMessageId = messageId;
        activeStatusText = status;
        if (previous != null && !previous.equals(messageId)) refreshStatusOf(previous);
        refreshStatusOf(messageId);
    }

    public void clearKruxAnswerStatus(String messageId) {
        if (messageId != null
                && messageId.equals(activeStatusMessageId)) {

            activeStatusMessageId = null;
            activeStatusText = null;
            refreshStatusOf(messageId);
        }
    }

    /** Met à jour seulement la ligne d'état de cette bulle (pas de redessin du chat entier : plus fluide, pas de saut). */
    private void refreshStatusOf(String messageId) {
        if (messageId == null) return;
        for (int i = messageList.size() - 1; i >= 0; i--) {
            if (messageId.equals(messageList.get(i).getId())) {
                notifyItemChanged(i, PAYLOAD_STATUS);
                return;
            }
        }
    }

    @Override
    public void onBindViewHolder(
            @NonNull RecyclerView.ViewHolder holder,
            int position,
            @NonNull java.util.List<Object> payloads
    ) {
        if (!payloads.isEmpty() && payloads.contains(PAYLOAD_STATUS) && holder instanceof AiViewHolder
                && position >= 0 && position < messageList.size()) {
            setupKruxAnswerStatus((AiViewHolder) holder, messageList.get(position));
            return;
        }
        super.onBindViewHolder(holder, position, payloads);
    }

    private void setupKruxAnswerStatus(
            AiViewHolder holder,
            ChatMessage message
    ) {
        if (holder.kruxAnswerStatusContainer == null
                || holder.tvKruxAnswerStatus == null) {
            return;
        }

        boolean active =
                activeStatusMessageId != null
                && activeStatusMessageId.equals(message.getId())
                && activeStatusText != null
                && !activeStatusText.trim().isEmpty();

        if (!active) {
            holder.kruxAnswerStatusContainer.setVisibility(
                    View.GONE
            );
            return;
        }

        boolean wasHidden = holder.kruxAnswerStatusContainer.getVisibility() != View.VISIBLE;
        holder.tvKruxAnswerStatus.setTextColor(secondaryTextColor);
        boolean changed = !activeStatusText.contentEquals(holder.tvKruxAnswerStatus.getText());
        holder.tvKruxAnswerStatus.setText(
                activeStatusText
        );

        holder.kruxAnswerStatusContainer.setVisibility(
                View.VISIBLE
        );
        if (wasHidden) {
            holder.kruxAnswerStatusContainer.setAlpha(0f);
            holder.kruxAnswerStatusContainer.animate().alpha(1f).setDuration(180).start();
        } else if (changed) {
            holder.tvKruxAnswerStatus.setAlpha(0.2f);
            holder.tvKruxAnswerStatus.animate().alpha(1f).setDuration(200).start();
        }
    }

    private void animateActionButton(@NonNull View button) {
        button.setOnTouchListener((v, event) -> {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    v.animate()
                            .scaleX(0.88f)
                            .scaleY(0.88f)
                            .alpha(0.82f)
                            .setDuration(70)
                            .start();
                    break;

                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    v.animate()
                            .scaleX(1f)
                            .scaleY(1f)
                            .alpha(1f)
                            .setDuration(230)
                            .setInterpolator(new OvershootInterpolator(2.4f))
                            .start();
                    break;
            }

            return false;
        });
    }

    /** Vrai pendant que Krux écrit le message : les boutons d'action des blocs de code restent cachés. */
    private boolean writing = false;

    private boolean userAskedForCode(AiViewHolder holder) {
        int pos = holder.getAdapterPosition();
        if (pos < 0) return true;
        for (int k = Math.min(pos, messageList.size()) - 1; k >= 0; k--) {
            ChatMessage m = messageList.get(k);
            if (m != null && m.isUser()) {
                String t = m.getText() == null ? "" : m.getText().toLowerCase();
                boolean chart = t.matches("(?s).*(graphique|graphe|chart|courbe|diagramme|histogramme|camembert|statistique|sch[eé]ma).*");
                boolean code = t.matches("(?s).*(\\bcode\\b|\\bhtml\\b|source|script|\\bcss\\b|fichier|\\bjs\\b|site|page|app).*");
                return !chart || code;
            }
        }
        return true;
    }

    private void renderMessage(
            AiViewHolder holder,
            String markdown
    ) {
        holder.messageContainer.removeAllViews();

        List<String> lines = splitLines(markdown);
        StringBuilder normal = new StringBuilder();
        int i = 0;

        while (i < lines.size()) {
            String line = lines.get(i);

            if (line.trim().startsWith("```")) {
                flushMarkdown(holder.messageContainer, normal.toString());
                normal.setLength(0);

                String info = line.trim().substring(3).trim();
                String language = extractLanguage(info);
                String fileName = extractFileName(info, "");

                List<String> codeLines = new ArrayList<>();
                i++;

                while (i < lines.size()
                        && !lines.get(i).trim().equals("```")) {
                    codeLines.add(lines.get(i));
                    i++;
                }

                String code = joinLines(codeLines);

                if (fileName.isEmpty()) {
                    fileName = extractFileNameFromCode(code);
                }

                boolean isVisuel = "visuel".equalsIgnoreCase(language);
                if (isVisuel || ("html".equalsIgnoreCase(language) && code.contains("<"))) {
                    if (i < lines.size()) {
                        addVisual(holder.messageContainer, code);
                    } else {
                        addVisualPending(holder.messageContainer);
                    }
                }
                if (!isVisuel) {
                    addCodeBlock(holder.messageContainer, language, fileName, code);
                }

                if (i < lines.size()) {
                    i++;
                }
                continue;
            }

            if (isTableStart(lines, i)) {
                flushMarkdown(holder.messageContainer, normal.toString());
                normal.setLength(0);

                int end = i;
                while (end < lines.size()
                        && isTableRow(lines.get(end))) {
                    end++;
                }

                addTable(
                        holder.messageContainer,
                        lines.subList(i, end)
                );

                i = end;
                continue;
            }

            if (com.virtixstudio.kruxai.utils.LinkButtons.isButtonLine(line)) {
                flushMarkdown(holder.messageContainer, normal.toString());
                normal.setLength(0);
                addLinkButtons(holder.messageContainer,
                        com.virtixstudio.kruxai.utils.LinkButtons.parse(line));
                i++;
                continue;
            }
            if (com.virtixstudio.kruxai.utils.LinkButtons.isPartial(line)) {
                i++; // bouton encore en cours d'écriture : masqué en attendant
                continue;
            }

            normal.append(line);
            if (i < lines.size() - 1) {
                normal.append('\n');
            }
            i++;
        }

        flushMarkdown(holder.messageContainer, normal.toString());
    }

    /** Boutons de lien arrondis, aux couleurs de la personnalisation. */
    private void addLinkButtons(LinearLayout container, List<String[]> buttons) {
        Context ctx = container.getContext();
        float d = ctx.getResources().getDisplayMetrics().density;
        for (String[] b : buttons) {
            final String url = b[1];
            TextView btn = new TextView(ctx);
            btn.setText(b[0]);
            btn.setTextSize(15);
            btn.setGravity(android.view.Gravity.CENTER_VERTICAL);
            int fg = com.virtixstudio.kruxai.ui.KruxTheme.get(ctx, "buttontext");
            btn.setTextColor(fg);
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(com.virtixstudio.kruxai.ui.KruxTheme.get(ctx, "button"));
            bg.setCornerRadius(100 * d);
            btn.setBackground(bg);
            btn.setPadding((int) (18 * d), (int) (11 * d), (int) (18 * d), (int) (11 * d));
            android.graphics.drawable.Drawable ic = ctx.getDrawable(R.drawable.ic_globe);
            if (ic != null) {
                ic = ic.mutate();
                ic.setTint(fg);
                ic.setBounds(0, 0, (int) (18 * d), (int) (18 * d));
                btn.setCompoundDrawablesRelative(ic, null, null, null);
                btn.setCompoundDrawablePadding((int) (10 * d));
            }
            btn.setOnClickListener(v ->
                    com.virtixstudio.kruxai.ui.LinkOpener.open(v.getContext(), url));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = (int) (4 * d);
            lp.bottomMargin = (int) (6 * d);
            container.addView(btn, lp);
        }
    }

    private void flushMarkdown(
            LinearLayout container,
            String text
    ) {
        if (text == null || text.trim().isEmpty()) return;

        text = normalizeInlineHtml(text);

        TextView tv = new TextView(container.getContext());
        tv.setLayoutParams(
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                )
        );
        tv.setTextColor(aiTextColor);
        tv.setTextSize(messageTextSize);
        tv.setTypeface(Typeface.create(messageFont, Typeface.NORMAL));
        // Le texte IA reste volontairement libre :
        // pas de gros rectangle autour de chaque paragraphe.
        tv.setBackgroundColor(Color.TRANSPARENT);
        tv.setLineSpacing(0, 1.16f);
        tv.setPadding(2, 2, 2, 9);

        markwon.setMarkdown(tv, replaceCitationMarkers(text));
        container.addView(tv);
    }


    /**
     * Remplace [n] par le titre réel de la source, avec son URL.
     * Les marqueurs situés dans du code Markdown restent inchangés.
     */
    private String replaceCitationMarkers(String text) {
        if (text == null || citationSources == null || citationSources.isEmpty()) {
            return text;
        }

        java.util.regex.Matcher matcher =
                java.util.regex.Pattern.compile("(?<![\\w])\\[(\\d{1,2})\\](?!\\s*\\()")
                        .matcher(text);

        StringBuilder out = new StringBuilder();
        int last = 0;
        int codeTicks = 0;

        while (matcher.find()) {
            // Suit les délimiteurs de code inline avant cette citation.
            for (int i = last; i < matcher.start();) {
                if (text.charAt(i) != '`') {
                    i++;
                    continue;
                }
                int j = i;
                while (j < matcher.start() && text.charAt(j) == '`') j++;
                int run = j - i;
                if (codeTicks == 0) codeTicks = run;
                else if (codeTicks == run) codeTicks = 0;
                i = j;
            }

            out.append(text, last, matcher.start());
            int index = Integer.parseInt(matcher.group(1)) - 1;

            if (codeTicks != 0 || index < 0 || index >= citationSources.size()) {
                out.append(matcher.group());
            } else {
                com.virtixstudio.kruxai.models.SearchResult source =
                        citationSources.get(index);
                String url = source.getUrl();
                String title = source.getTitle();

                if (url == null || !(url.startsWith("https://") || url.startsWith("http://"))) {
                    out.append(matcher.group());
                } else {
                    if (title == null || title.trim().isEmpty()) {
                        title = source.getDomain();
                    }
                    if (title == null || title.trim().isEmpty()) {
                        title = "Source " + (index + 1);
                    }

                    title = title.trim()
                            .replace("\\", "\\\\")
                            .replace("[", "\\[")
                            .replace("]", "\\]")
                            .replace("*", "\\*")
                            .replace("_", "\\_")
                            .replace("`", "\\`");

                    out.append("[").append(title).append("](<")
                            .append(url.replace(">", "%3E"))
                            .append(">)");
                }
            }
            last = matcher.end();
        }

        return out.append(text.substring(last)).toString();
    }

    private String normalizeInlineHtml(String text) {
        if (text == null || text.isEmpty()) {
            return "";
        }

        return text
                .replaceAll("(?i)<br\\s*/?>", "\\n")
                .replaceAll("(?i)</p\\s*>", "\\n\\n")
                .replaceAll("(?i)<p\\s*>", "")
                .replaceAll("(?i)<div\\s*>", "")
                .replaceAll("(?i)</div\\s*>", "\\n")
                .replaceAll("(?i)<li\\s*>", "\\n• ")
                .replaceAll("(?i)</li\\s*>", "")
                .replaceAll("&nbsp;", " ");
    }

    private static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    private void addVisual(LinearLayout container, final String code) {
        final Context context = container.getContext();
        int accent = com.virtixstudio.kruxai.ui.KruxTheme.get(context, "accent");
        LinearLayout.LayoutParams vp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        vp.setMargins(4, 6, 4, 4);
        container.addView(com.virtixstudio.kruxai.ui.VisualViewer.inline(context, code), vp);

        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        String[] labels = {"Copier le code", "Plein écran"};
        for (int k = 0; k < labels.length; k++) {
            final int which = k;
            TextView b = new TextView(context);
            b.setText(labels[k]);
            b.setTextColor(accent);
            b.setTextSize(12);
            b.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            b.setPadding(dp(context, 8), dp(context, 6), dp(context, 12), dp(context, 6));
            b.setOnClickListener(v -> {
                if (which == 0) copyText(context, code, "Code copié");
                else com.virtixstudio.kruxai.ui.VisualViewer.show(context, code);
            });
            row.addView(b);
        }
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rp.setMargins(4, 0, 4, 8);
        // aucun bouton sous le visuel
    }

    private void addVisualPending(LinearLayout container) {
        Context context = container.getContext();
        TextView t = new TextView(context);
        t.setText("Visuel en préparation…");
        t.setTextColor(com.virtixstudio.kruxai.ui.KruxTheme.get(context, "text2"));
        t.setTextSize(13);
        t.setPadding(dp(context, 8), dp(context, 10), dp(context, 8), dp(context, 10));
        container.addView(t);
    }

    private void addCodeBlock(
            LinearLayout container,
            String language,
            String fileName,
            String code
    ) {
        Context context = container.getContext();

        // Couleurs du bloc : tout vient du thème de l'app (palette + personnalisations).
        int accent = com.virtixstudio.kruxai.ui.KruxTheme.get(context, "accent");
        int textColor = com.virtixstudio.kruxai.ui.KruxTheme.codeText(context);
        int text2 = com.virtixstudio.kruxai.ui.KruxTheme.get(context, "text2");
        int blockBg = com.virtixstudio.kruxai.ui.KruxTheme.codeBg(context);
        int headerBg = androidx.core.graphics.ColorUtils.blendARGB(blockBg, accent, 0.10f);
        int border = androidx.core.graphics.ColorUtils.setAlphaComponent(accent, 70);
        float radius = Math.min(com.virtixstudio.kruxai.ui.KruxTheme.radiusDp(context), 16) *
                context.getResources().getDisplayMetrics().density;

        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(0, 0, 0, 0);

        GradientDrawable background = new GradientDrawable();
        background.setColor(blockBg);
        background.setCornerRadius(radius);
        background.setStroke(Math.max(1, dp(context, 0.8f)), border);
        card.setBackground(background);
        card.setClipToOutline(true);

        // Bandeau compact : capsule du langage, nom de fichier, actions.
        LinearLayout header = new LinearLayout(context);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(context, 8), dp(context, 3), dp(context, 4), dp(context, 3));
        GradientDrawable headerShape = new GradientDrawable();
        headerShape.setColor(headerBg);
        headerShape.setCornerRadii(new float[]{radius, radius, radius, radius, 0, 0, 0, 0});
        header.setBackground(headerShape);

        TextView languageView = new TextView(context);
        languageView.setText(
                language.isEmpty()
                        ? "CODE"
                        : language.toUpperCase(Locale.ROOT)
        );
        languageView.setTextColor(accent);
        languageView.setTextSize(10);
        languageView.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        languageView.setSingleLine(true);
        languageView.setPadding(dp(context, 8), dp(context, 1), dp(context, 8), dp(context, 1));
        GradientDrawable capsule = new GradientDrawable();
        capsule.setColor(androidx.core.graphics.ColorUtils.setAlphaComponent(accent, 40));
        capsule.setCornerRadius(dp(context, 999));
        languageView.setBackground(capsule);

        header.addView(
                languageView,
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                )
        );

        if (!fileName.isEmpty()) {
            TextView fileView = new TextView(context);
            fileView.setText(fileName);
            fileView.setTextColor(text2);
            fileView.setTextSize(10.5f);
            fileView.setSingleLine(true);
            fileView.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);

            LinearLayout.LayoutParams fp =
                    new LinearLayout.LayoutParams(
                            0,
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            1f
                    );
            fp.setMargins(dp(context, 8), 0, dp(context, 6), 0);
            header.addView(fileView, fp);
        } else {
            Space spacer = new Space(context);
            header.addView(
                    spacer,
                    new LinearLayout.LayoutParams(
                            0,
                            1,
                            1f
                    )
            );
        }

        // Actions : icônes seules, à droite de l'en-tête du bloc.
        final boolean term = "terminal".equals(language);
        final boolean hideActions = term || writing;
        boolean isHtml = !hideActions && com.virtixstudio.kruxai.ui.HtmlPreviewActivity.looksLikeHtml(language, code);
        ImageButton preview = isHtml
                ? createCodeAction(context, R.drawable.ic_play, "Aperçu de la page", text2)
                : null;
        ImageButton share = createCodeAction(context, R.drawable.ic_share, "Partager le code", text2);
        ImageButton copy = createCodeAction(context, R.drawable.ic_copy, "Copier le code", text2);
        ImageButton download = createCodeAction(context, R.drawable.ic_download, "Télécharger le code", text2);
        if (preview != null) {
            preview.setOnClickListener(v -> com.virtixstudio.kruxai.ui.HtmlPreviewActivity.open(context, fileName, code));
            header.addView(preview);
        }
        if (!hideActions) {
            header.addView(share);
            header.addView(copy);
            header.addView(download);
        }

        HorizontalScrollView scroll = new HorizontalScrollView(context);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.setFillViewport(false);

        TextView codeView = new TextView(context);
        codeView.setText(com.virtixstudio.kruxai.utils.SyntaxHighlighter.highlight(
                code,
                language,
                com.virtixstudio.kruxai.ui.KruxTheme.codePalette(context)));
        codeView.setTextColor(textColor);
        codeView.setTextSize(12.5f);
        codeView.setTypeface(Typeface.MONOSPACE);
        codeView.setGravity(Gravity.TOP | Gravity.START);
        codeView.setPadding(dp(context, 12), dp(context, 8), dp(context, 12), dp(context, 10));
        codeView.setHorizontallyScrolling(true);
        codeView.setTextIsSelectable(!term);

        scroll.addView(
                codeView,
                new ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                )
        );

        card.addView(header);
        card.addView(scroll);

        LinearLayout.LayoutParams cp =
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                );
        cp.setMargins(4, 5, 4, 10);
        container.addView(card, cp);

        copy.setOnClickListener(v -> copyText(context, code, "Code copié"));

        share.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_SEND);
            intent.setType("text/plain");
            intent.putExtra(Intent.EXTRA_TEXT, code);
            context.startActivity(
                    Intent.createChooser(intent, "Partager le code")
            );
        });

        String extension = extensionForLanguage(language);
        String prefix = sanitizeFileName(fileName);

        if (prefix.isEmpty()) {
            prefix = "krux_code";
        }

        if (prefix.endsWith(extension)) {
            prefix = prefix.substring(
                    0,
                    prefix.length() - extension.length()
            );
        }

        String finalPrefix = prefix;

        download.setOnClickListener(v ->
                FileUtils.saveTextFile(
                        context,
                        code,
                        finalPrefix,
                        extension,
                        mimeForExtension(extension)
                )
        );
    }

    private ImageButton createCodeAction(Context context, int icon, String description, int tint) {
        ImageButton button = new ImageButton(context);
        button.setImageResource(icon);
        button.setColorFilter(tint);
        button.setBackgroundColor(Color.TRANSPARENT);
        button.setContentDescription(description);
        button.setScaleType(ImageView.ScaleType.FIT_CENTER);
        int pad = dp(context, 6);
        button.setPadding(pad, pad, pad, pad);
        LinearLayout.LayoutParams actionParams =
                new LinearLayout.LayoutParams(dp(context, 28), dp(context, 28));
        actionParams.setMargins(dp(context, 1), 0, dp(context, 1), 0);
        button.setLayoutParams(actionParams);
        return button;
    }

    private void addTable(
            LinearLayout container,
            List<String> lines
    ) {
        if (lines.size() < 2) return;

        Context context = container.getContext();

        TableLayout table = new TableLayout(context);
        table.setStretchAllColumns(false);
        table.setShrinkAllColumns(false);
        table.setPadding(8, 4, 8, 4);

        int rowIndex = 0;

        for (String line : lines) {
            if (isSeparatorRow(line)) continue;

            List<String> cells = splitTableCells(line);
            TableRow row = new TableRow(context);

            for (String cell : cells) {
                TextView tv = new TextView(context);
                tv.setText(cell.trim());
                tv.setTextColor(
                        rowIndex == 0
                                ? (androidx.core.graphics.ColorUtils.calculateLuminance(
                                        darkenColor(userBubbleColor, 0.75f)) > 0.5f
                                        ? Color.BLACK : Color.WHITE)
                                : secondaryTextColor
                );
                tv.setTextSize(rowIndex == 0 ? 13.5f : 13f);
                tv.setTypeface(
                        Typeface.create(
                                Typeface.DEFAULT,
                                rowIndex == 0
                                        ? Typeface.BOLD
                                        : Typeface.NORMAL
                        )
                );
                tv.setGravity(Gravity.CENTER_VERTICAL);
                tv.setMinHeight(52);
                tv.setPadding(18, 14, 18, 14);

                GradientDrawable bg = new GradientDrawable();
                bg.setColor(
                        rowIndex == 0
                                ? darkenColor(userBubbleColor, 0.75f)
                                : codeBackgroundColor
                );
                bg.setCornerRadius(14);
                bg.setStroke(
                        1,
                        rowIndex == 0
                                ? accentColor
                                : codeBorderColor
                );
                tv.setBackground(bg);

                TableRow.LayoutParams cellParams =
                        new TableRow.LayoutParams(
                                ViewGroup.LayoutParams.WRAP_CONTENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT
                        );
                cellParams.setMargins(3, 3, 3, 3);

                row.addView(tv, cellParams);
            }

            table.addView(row);
            rowIndex++;
        }

        HorizontalScrollView scroll = new HorizontalScrollView(context);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.setFillViewport(false);
        scroll.addView(table);

        LinearLayout.LayoutParams p =
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                );
        p.setMargins(4, 4, 4, 10);

        container.addView(scroll, p);
    }

    private boolean isTableStart(List<String> lines, int index) {
        if (index + 1 >= lines.size()) return false;

        String first = lines.get(index);
        String second = lines.get(index + 1);

        return isTableRow(first) && isSeparatorRow(second);
    }

    private boolean isTableRow(String line) {
        if (line == null) return false;
        String s = line.trim();
        return s.contains("|") && !s.startsWith("```");
    }

    private boolean isSeparatorRow(String line) {
        if (!isTableRow(line)) return false;

        String s = line.trim()
                .replace("|", "")
                .replace(":", "")
                .replace("-", "")
                .replace(" ", "");

        return s.isEmpty();
    }

    private List<String> splitTableCells(String line) {
        String s = line.trim();

        if (s.startsWith("|")) {
            s = s.substring(1);
        }

        if (s.endsWith("|")) {
            s = s.substring(0, s.length() - 1);
        }

        List<String> result = new ArrayList<>();

        for (String part : s.split("\\|", -1)) {
            result.add(
                    part.trim()
                            .replace("\\|", "|")
            );
        }

        return result;
    }

    private List<String> splitLines(String text) {
        List<String> result = new ArrayList<>();

        String[] parts = text.replace("\r", "").split("\n", -1);

        for (String part : parts) {
            result.add(part);
        }

        return result;
    }

    private String joinLines(List<String> lines) {
        StringBuilder b = new StringBuilder();

        for (int i = 0; i < lines.size(); i++) {
            b.append(lines.get(i));

            if (i < lines.size() - 1) {
                b.append('\n');
            }
        }

        return b.toString();
    }

    private String extractLanguage(String info) {
        if (info == null || info.isEmpty()) return "";

        String[] parts = info.split("\\s+");

        for (String part : parts) {
            if (part.contains("=")
                    || part.toLowerCase(Locale.ROOT).startsWith("filename")) {
                continue;
            }

            return part.replaceAll("[^A-Za-z0-9+#.-]", "");
        }

        return "";
    }

    private String extractFileName(
            String info,
            String fallback
    ) {
        if (info == null) return fallback;

        String lower = info.toLowerCase(Locale.ROOT);

        String[] keys = {
                "filename=",
                "file=",
                "name="
        };

        for (String key : keys) {
            int pos = lower.indexOf(key);

            if (pos >= 0) {
                String value = info.substring(pos + key.length())
                        .trim()
                        .split("\\s+")[0];

                return sanitizeFileName(value);
            }
        }

        return fallback;
    }

    private String extractFileNameFromCode(String code) {
        if (code == null) return "";

        String[] lines = code.split("\n");

        for (String line : lines) {
            String s = line.trim();

            String lower = s.toLowerCase(Locale.ROOT);

            String[] markers = {
                    "filename:",
                    "file:",
                    "name:"
            };

            for (String marker : markers) {
                int pos = lower.indexOf(marker);

                if (pos >= 0) {
                    String value = s.substring(
                            pos + marker.length()
                    ).trim();

                    value = value.replaceAll(
                            "^[#/*<>\\s]+|[#/*<>\\s]+$",
                            ""
                    );

                    if (!value.isEmpty()
                            && value.length() < 120) {
                        return sanitizeFileName(value);
                    }
                }
            }
        }

        return "";
    }

    private String sanitizeFileName(String name) {
        if (name == null) return "";

        String clean = name.trim()
                .replaceAll("[\\\\/:*?\"<>|]", "_");

        return clean.isEmpty() ? "" : clean;
    }

    private String extensionForLanguage(String language) {
        String l = language == null
                ? ""
                : language.toLowerCase(Locale.ROOT);

        if (l.equals("java")) return ".java";
        if (l.equals("kotlin") || l.equals("kt")) return ".kt";
        if (l.equals("javascript") || l.equals("js")) return ".js";
        if (l.equals("typescript") || l.equals("ts")) return ".ts";
        if (l.equals("python") || l.equals("py")) return ".py";
        if (l.equals("html")) return ".html";
        if (l.equals("css")) return ".css";
        if (l.equals("scss")) return ".scss";
        if (l.equals("xml")) return ".xml";
        if (l.equals("json")) return ".json";
        if (l.equals("yaml") || l.equals("yml")) return ".yml";
        if (l.equals("sql")) return ".sql";
        if (l.equals("php")) return ".php";
        if (l.equals("c")) return ".c";
        if (l.equals("cpp") || l.equals("c++")) return ".cpp";
        if (l.equals("csharp") || l.equals("cs")) return ".cs";
        if (l.equals("go") || l.equals("golang")) return ".go";
        if (l.equals("rust") || l.equals("rs")) return ".rs";
        if (l.equals("swift")) return ".swift";
        if (l.equals("dart")) return ".dart";
        if (l.equals("bash") || l.equals("sh") || l.equals("shell")) return ".sh";
        if (l.equals("markdown") || l.equals("md")) return ".md";

        return ".txt";
    }

    private String mimeForExtension(String extension) {
        if (extension == null) return "text/plain";

        if (extension.equals(".html")) return "text/html";
        if (extension.equals(".css")) return "text/css";
        if (extension.equals(".json")) return "application/json";
        if (extension.equals(".xml")) return "application/xml";
        if (extension.equals(".js")) return "text/javascript";
        if (extension.equals(".ts")) return "text/typescript";
        if (extension.equals(".svg")) return "image/svg+xml";

        return "text/plain";
    }

    private void copyText(
            Context context,
            String text,
            String message
    ) {
        ClipboardManager clipboard =
                (ClipboardManager)
                        context.getSystemService(
                                Context.CLIPBOARD_SERVICE
                        );

        if (clipboard != null) {
            clipboard.setPrimaryClip(
                    ClipData.newPlainText("Krux", text)
            );

            Toast.makeText(
                    context,
                    message,
                    Toast.LENGTH_SHORT
            ).show();
        }
    }

    private Markwon buildMarkwon(Context context) {
        return Markwon.builder(context)
                .usePlugin(TablePlugin.create(context))
                .usePlugin(new AbstractMarkwonPlugin() {
                    @Override
                    public void configureConfiguration(@NonNull io.noties.markwon.MarkwonConfiguration.Builder builder) {
                        // les liens de la réponse s'ouvrent dans le navigateur intégré
                        builder.linkResolver((view, link) -> {
                            if (link != null && (link.startsWith("http://") || link.startsWith("https://"))) {
                                com.virtixstudio.kruxai.ui.LinkOpener.open(view.getContext(), link);
                            } else if (link != null) {
                                try {
                                    android.content.Intent it = new android.content.Intent(
                                            android.content.Intent.ACTION_VIEW, android.net.Uri.parse(link));
                                    view.getContext().startActivity(it);
                                } catch (Exception ignored) { }
                            }
                        });
                    }
                    @Override
                    public void configureTheme(@NonNull MarkwonTheme.Builder builder) {
                        builder.codeBlockBackgroundColor(codeBackgroundColor)
                                .codeBlockTextColor(codeTextColor)
                                .codeBackgroundColor(codeBackgroundColor)
                                .codeTextColor(codeTextColor)
                                .blockQuoteColor(accentColor)
                                .linkColor(accentColor);
                    }
                })
                .build();
    }

    private void applyAiTheme(AiViewHolder holder) {
        // Réflexion discrète : une ligne grise sans fond, comme les résumés de réflexion de Claude.
        holder.layoutReasoning.setBackgroundColor(android.graphics.Color.TRANSPARENT);

        holder.ivArrowReasoning.setColorFilter(secondaryTextColor);

        View clock = holder.btnToggleReasoning.getChildCount() > 0
                ? holder.btnToggleReasoning.getChildAt(0)
                : null;
        if (clock instanceof ImageView) {
            ((ImageView) clock).setColorFilter(secondaryTextColor);
        }

        View title = holder.btnToggleReasoning.getChildCount() > 1
                ? holder.btnToggleReasoning.getChildAt(1)
                : null;

        if (title instanceof TextView) {
            ((TextView) title).setTextColor(secondaryTextColor);
        }

        holder.tvReasoningContent.setTextColor(secondaryTextColor);

        if (holder.layoutSources.getChildCount() > 0) {
            View sourceTitle = holder.layoutSources.getChildAt(0);
            if (sourceTitle instanceof TextView) {
                ((TextView) sourceTitle).setTextColor(accentColor);
            }
        }

        int[] actionIds = {
                R.id.btnCopy,
                R.id.btnShare,
                R.id.btnDownload,
                R.id.btnSpeak,
                R.id.btnFeedbackPositive,
                R.id.btnFeedbackNegative
        };

        for (int id : actionIds) {
            View view = holder.itemView.findViewById(id);
            if (view instanceof ImageButton) {
                ((ImageButton) view).setColorFilter(secondaryTextColor);
            }
        }
    }

    private int darkenColor(int color, float factor) {
        int r = Math.max(0, Math.min(255, Math.round(Color.red(color) * factor)));
        int g = Math.max(0, Math.min(255, Math.round(Color.green(color) * factor)));
        int b = Math.max(0, Math.min(255, Math.round(Color.blue(color) * factor)));
        return Color.rgb(r, g, b);
    }

    private void setupSources(
            AiViewHolder holder,
            Context context,
            ChatMessage message
    ) {
        final java.util.List<com.virtixstudio.kruxai.models.SearchResult> src = message.getSources();
        if (src == null || src.isEmpty()) {
            holder.layoutSources.setVisibility(View.GONE);
            return;
        }
        holder.layoutSources.setVisibility(View.VISIBLE);
        View pill = holder.layoutSources.findViewById(R.id.sourcesPill);
        com.virtixstudio.kruxai.ui.SourceStackView stack = holder.layoutSources.findViewById(R.id.sourceStack);
        TextView label = holder.layoutSources.findViewById(R.id.tvSourcesLabel);
        if (pill == null || stack == null || label == null) return;

        int card = com.virtixstudio.kruxai.ui.KruxTheme.get(context, "input");
        GradientDrawable g = new GradientDrawable();
        g.setColor(card);
        g.setCornerRadius(17 * context.getResources().getDisplayMetrics().density);
        pill.setBackground(g);
        stack.setRingColor(card);
        label.setTextColor(com.virtixstudio.kruxai.ui.KruxTheme.get(context, "text"));
        label.setText(src.size() == 1 ? "1 source" : src.size() + " sources");

        java.util.List<String> domains = new java.util.ArrayList<>();
        for (com.virtixstudio.kruxai.models.SearchResult r : src) {
            String d = r.getDomain();
            if (d != null && !domains.contains(d)) domains.add(d);
        }
        stack.setRingColor(card);
        stack.setDomains(domains, 3);
        pill.setOnClickListener(v -> com.virtixstudio.kruxai.ui.SourcesSheet.show(v.getContext(), src));
    }

    /** Titre d'une ligne : étape en cours (live) ou nombre d'étapes (terminé). */
    static String reasoningTitle(String reasoning, boolean live) {
        String last = "";
        for (String line : reasoning.replace("\u200B", "\n").split("\\n")) {
            String t = line.replaceAll("^[\\s•·*\\-–—✓✔✅☑⋯…>]+", "").trim();
            if (t.isEmpty()) continue;
            last = t;
        }
        if (live) {
            if (last.isEmpty()) return "Réflexion en cours…";
            if (last.length() > 70) last = last.substring(0, 70).trim();
            return (last.endsWith("…") || last.endsWith(".")) ? last : last + "…";
        }
        return "Réflexion";
    }

    private void setupReasoning(
            AiViewHolder holder,
            ChatMessage message
    ) {
        String reasoning = message.getReasoning();

        if (reasoning != null && !reasoning.trim().isEmpty()) {

            // Une seule ligne grise : l'étape en cours pendant que Krux travaille, puis « Réflexion · N étapes ».
            // Le détail ne s'ouvre que si l'utilisateur appuie dessus.
            boolean live = message.isStreaming();
            boolean open = expandedReasoning.contains(message);
            holder.layoutReasoning.setVisibility(View.VISIBLE);
            holder.tvReasoningContent.setText(reasoning.replace("\u200B", "\n\n").trim());
            holder.tvReasoningContent.setVisibility(View.GONE);
            holder.ivArrowReasoning.setRotation(0);
            TextView stepsTitle = holder.btnToggleReasoning.findViewById(R.id.tvReasoningTitle);
            if (stepsTitle != null) stepsTitle.setText(reasoningTitle(reasoning, live));

            holder.btnToggleReasoning.setOnClickListener(v -> com.virtixstudio.kruxai.ui.ReasoningSheet.show(
                    v.getContext(), message.getReasoning(), message.isStreaming(), message.getId()));

        } else {

            holder.layoutReasoning.setVisibility(View.GONE);
            holder.tvReasoningContent.setVisibility(View.GONE);
        }
    }

    /** Hors réseau : à la place de la barre copier / partager / télécharger, un seul bouton « Réessayer » au centre. */
    private void showWaitingButton(final AiViewHolder holder, final Context context, final ChatMessage message) {
        if (holder.btnWaiting == null) {
            if (!(holder.layoutActions.getParent() instanceof LinearLayout)) return;
            LinearLayout parent = (LinearLayout) holder.layoutActions.getParent();
            float d = context.getResources().getDisplayMetrics().density;
            TextView b = new TextView(context);
            b.setText("Réessayer");
            b.setTextSize(14);
            b.setTypeface(null, android.graphics.Typeface.BOLD);
            b.setGravity(android.view.Gravity.CENTER);
            b.setCompoundDrawablePadding((int) (8 * d));
            b.setPadding((int) (22 * d), 0, (int) (22 * d), 0);
            b.setClickable(true);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, (int) (44 * d));
            lp.gravity = android.view.Gravity.CENTER_HORIZONTAL;
            lp.topMargin = (int) (10 * d);
            lp.bottomMargin = (int) (4 * d);
            parent.addView(b, parent.indexOfChild(holder.layoutActions) + 1, lp);
            holder.btnWaiting = b;
        }
        TextView b = holder.btnWaiting;
        final boolean stopped = message.isStopped() && !message.isStreaming() && !message.isWaiting();
        if (!message.isWaiting() && !stopped) { b.setVisibility(View.GONE); return; }
        b.setText(stopped ? "Continuer" : "Réessayer");
        b.setVisibility(View.VISIBLE);
        int btn = com.virtixstudio.kruxai.ui.KruxTheme.get(context, "button");
        int txt = com.virtixstudio.kruxai.ui.KruxTheme.get(context, "buttontext");
        GradientDrawable g = new GradientDrawable();
        g.setColor(btn);
        g.setCornerRadius(com.virtixstudio.kruxai.ui.KruxTheme.radiusDp(context) * context.getResources().getDisplayMetrics().density);
        b.setBackground(g);
        b.setTextColor(txt);
        android.graphics.drawable.Drawable ic = androidx.core.content.ContextCompat.getDrawable(context, R.drawable.ic_retry);
        if (ic != null) {
            ic = ic.mutate();
            ic.setTint(txt);
            int s = (int) (18 * context.getResources().getDisplayMetrics().density);
            ic.setBounds(0, 0, s, s);
            b.setCompoundDrawables(ic, null, null, null);
        }
        b.setOnClickListener(v -> {
            if (stopped) { if (continueListener != null) continueListener.onContinue(message); }
            else if (waitingRetryListener != null) waitingRetryListener.onRetryNow(message);
        });
    }

    private void setupActions(
            AiViewHolder holder,
            Context context,
            ChatMessage message
    ) {
        showWaitingButton(holder, context, message);
        if (message.isWaiting() || message.isHideActions()
                || com.virtixstudio.kruxai.utils.ImageGallery.has(message.getText())) {
            holder.layoutActions.setVisibility(View.GONE);
            return;
        }
        if (message.isStreaming()) {
            holder.layoutActions.setVisibility(View.GONE);
            holder.layoutActions.setAlpha(0f);
        } else {
            holder.layoutActions.setVisibility(View.VISIBLE);
            holder.layoutActions.setAlpha(0f);

            holder.layoutActions.post(() ->
                    holder.layoutActions.animate()
                            .alpha(1f)
                            .setDuration(220)
                            .start()
            );
        }

        holder.btnCopy.setOnClickListener(v -> {
            ClipboardManager clipboard =
                    (ClipboardManager)
                            context.getSystemService(
                                    Context.CLIPBOARD_SERVICE
                            );

            ClipData clip =
                    ClipData.newPlainText(
                            "Krux",
                            com.virtixstudio.kruxai.utils.FileDelivery.stripForDisplay(message.getText())
                    );

            if (clipboard != null) {
                clipboard.setPrimaryClip(clip);

                Toast.makeText(
                        context,
                        "Copié",
                        Toast.LENGTH_SHORT
                ).show();
            }
        });

        holder.btnShare.setOnClickListener(v -> {
            Intent shareIntent =
                    new Intent(Intent.ACTION_SEND);

            shareIntent.setType("text/plain");

            shareIntent.putExtra(
                    Intent.EXTRA_TEXT,
                    com.virtixstudio.kruxai.utils.FileDelivery.stripForDisplay(message.getText())
            );

            context.startActivity(
                    Intent.createChooser(
                            shareIntent,
                            "Partager"
                    )
            );
        });

        holder.btnDownload.setOnClickListener(v ->
                FileUtils.saveTextFile(
                        context,
                        message.getText(),
                        "Krux_Export"
                )
        );

        holder.btnSpeak.setOnClickListener(v -> {
            if (speechListener != null) {
                speechListener.onSpeakRequested(
                        com.virtixstudio.kruxai.utils.FileDelivery.stripForDisplay(message.getText())
                );
            }
        });

        animateActionButton(holder.btnCopy);
        animateActionButton(holder.btnShare);
        animateActionButton(holder.btnDownload);
        animateActionButton(holder.btnSpeak);
    }

    private void setupFeedback(
            AiViewHolder holder,
            ChatMessage message
    ) {
        String rawMessageId = message.getId();

        final String messageId =
                (rawMessageId == null || rawMessageId.isEmpty())
                        ? String.valueOf(message.getTimestamp())
                        : rawMessageId;

        String state = feedbackStates.get(messageId);

        resetFeedbackButtons(holder);

        if ("positive".equals(state)) {
            holder.btnFeedbackPositive.setAlpha(1.0f);
            holder.btnFeedbackPositive.setColorFilter(
                    0xFF22C55E
            );
            holder.btnFeedbackNegative.setAlpha(0.35f);

        } else if ("negative".equals(state)) {

            holder.btnFeedbackNegative.setAlpha(1.0f);
            holder.btnFeedbackNegative.setColorFilter(
                    0xFFEF4444
            );
            holder.btnFeedbackPositive.setAlpha(0.35f);
        }

        holder.btnFeedbackPositive.setOnClickListener(v -> {

            if ("positive".equals(feedbackStates.get(messageId))) {
                return;
            }

            feedbackStates.put(messageId, "positive");

            if (feedbackListener != null) {
                feedbackListener.onFeedbackRequested(
                        message,
                        "positive"
                );
            }

            notifyItemChanged(
                    holder.getAdapterPosition()
            );
        });

        holder.btnFeedbackNegative.setOnClickListener(v -> {

            if ("negative".equals(feedbackStates.get(messageId))) {
                return;
            }

            feedbackStates.put(messageId, "negative");

            if (feedbackListener != null) {
                feedbackListener.onFeedbackRequested(
                        message,
                        "negative"
                );
            }

            notifyItemChanged(
                    holder.getAdapterPosition()
            );
        });
    }

    private void resetFeedbackButtons(AiViewHolder holder) {

        holder.btnFeedbackPositive.clearColorFilter();
        holder.btnFeedbackNegative.clearColorFilter();

        holder.btnFeedbackPositive.setAlpha(0.75f);
        holder.btnFeedbackNegative.setAlpha(0.75f);
    }

    public void setFeedbackState(
            String messageId,
            String type
    ) {
        if (messageId == null) return;

        feedbackStates.put(messageId, type);

        for (int i = 0; i < messageList.size(); i++) {

            ChatMessage message = messageList.get(i);

            if (messageId.equals(message.getId())) {
                notifyItemChanged(i);
                break;
            }
        }
    }

    @Override
    public int getItemCount() {
        return messageList.size();
    }

    private void bindUserImages(UserViewHolder h, List<String> ids) {
        final Context ctx = h.itemView.getContext();
        h.imgRow.removeAllViews();
        if (ids.isEmpty()) { h.imgRow.setVisibility(View.GONE); return; }
        h.imgRow.setVisibility(View.VISIBLE);
        float d = ctx.getResources().getDisplayMetrics().density;
        int size = (int) ((ids.size() == 1 ? 200 : 110) * d);
        for (String id : ids) {
            final java.io.File f = new java.io.File(com.virtixstudio.kruxai.utils.ChatImages.dir(ctx), id);
            android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
            o.inSampleSize = 2;
            android.graphics.Bitmap bmp = f.exists() ? android.graphics.BitmapFactory.decodeFile(f.getAbsolutePath(), o) : null;
            if (bmp == null) continue;
            ImageView iv = new ImageView(ctx);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
            lp.setMargins((int) (3 * d), 0, 0, 0);
            iv.setLayoutParams(lp);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setImageBitmap(bmp);
            iv.setClipToOutline(true);
            android.graphics.drawable.GradientDrawable clip = new android.graphics.drawable.GradientDrawable();
            clip.setCornerRadius(bubbleRadius);
            iv.setBackground(clip);
            iv.setContentDescription("Image envoyée");
            iv.setOnClickListener(v -> showFullImage(ctx, f));
            h.imgRow.addView(iv);
        }
    }

    private void showFullImage(Context ctx, java.io.File f) {
        android.graphics.Bitmap bmp = android.graphics.BitmapFactory.decodeFile(f.getAbsolutePath());
        if (bmp == null) return;
        android.app.Dialog dlg = new android.app.Dialog(ctx, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        ImageView iv = new ImageView(ctx);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iv.setImageBitmap(bmp);
        iv.setBackgroundColor(0xFF000000);
        iv.setOnClickListener(v -> dlg.dismiss());
        dlg.setContentView(iv);
        dlg.show();
    }

    static class UserViewHolder
            extends RecyclerView.ViewHolder {

        TextView tvMessage;
        LinearLayout imgRow;
        UserViewHolder(@NonNull View itemView) {
            super(itemView);
            imgRow = itemView.findViewById(R.id.imgRow);

            tvMessage = itemView.findViewById(R.id.tvMessage);
        }
    }

    static class AiViewHolder
            extends RecyclerView.ViewHolder {

        LinearLayout messageContainer;
        LinearLayout kruxAnswerStatusContainer;
        TextView tvKruxAnswerStatus;
        TextView tvReasoningContent;

        LinearLayout layoutReasoning;
        LinearLayout btnToggleReasoning;
        LinearLayout layoutSources;
        LinearLayout layoutActions;
        TextView btnWaiting;

        ImageView ivArrowReasoning;

        RecyclerView rvSources;

        ImageButton btnCopy;
        ImageButton btnShare;
        ImageButton btnDownload;
        ImageButton btnSpeak;

        ImageButton btnFeedbackPositive;
        ImageButton btnFeedbackNegative;

        AiViewHolder(@NonNull View itemView) {
            super(itemView);

            messageContainer =
                    itemView.findViewById(
                            R.id.messageContainer
                    );

            kruxAnswerStatusContainer =
                    itemView.findViewById(
                            R.id.kruxAnswerStatusContainer
                    );

            tvKruxAnswerStatus =
                    itemView.findViewById(
                            R.id.tvKruxAnswerStatus
                    );

            tvReasoningContent =
                    itemView.findViewById(
                            R.id.tvReasoningContent
                    );

            layoutReasoning =
                    itemView.findViewById(
                            R.id.layoutReasoning
                    );

            btnToggleReasoning =
                    itemView.findViewById(
                            R.id.btnToggleReasoning
                    );

            ivArrowReasoning =
                    itemView.findViewById(
                            R.id.ivArrowReasoning
                    );

            layoutSources =
                    itemView.findViewById(
                            R.id.layoutSources
                    );

            layoutActions =
                    itemView.findViewById(
                            R.id.layoutActions
                    );

            rvSources =
                    itemView.findViewById(
                            R.id.rvSources
                    );

            btnCopy =
                    itemView.findViewById(
                            R.id.btnCopy
                    );

            btnShare =
                    itemView.findViewById(
                            R.id.btnShare
                    );

            btnDownload =
                    itemView.findViewById(
                            R.id.btnDownload
                    );

            btnSpeak =
                    itemView.findViewById(
                            R.id.btnSpeak
                    );

            btnFeedbackPositive =
                    itemView.findViewById(
                            R.id.btnFeedbackPositive
                    );

            btnFeedbackNegative =
                    itemView.findViewById(
                            R.id.btnFeedbackNegative
                    );
        }
    }
}
