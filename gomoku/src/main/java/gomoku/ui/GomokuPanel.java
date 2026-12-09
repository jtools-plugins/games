package gomoku.ui;

import gomoku.ai.Difficulty;
import gomoku.ai.GomokuAi;
import gomoku.game.BoardNotation;
import gomoku.game.BoardPoint;
import gomoku.game.GameResult;
import gomoku.game.GomokuGame;
import gomoku.game.Stone;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSeparator;
import javax.swing.JTextArea;
import javax.swing.ScrollPaneConstants;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 五子棋面板：棋盘在左，控制与信息在右。
 *
 * <p>状态变更集中在本类（{@link #play}/{@link #undo}/{@link #reset}），棋盘只回抛点击意图。
 * 电脑思考在后台线程进行，结果回到 EDT 前先校验面板是否已关闭与思考序号是否仍有效，
 * 避免关闭面板或用户抢先落子后旧结果覆盖新状态。</p>
 */
public final class GomokuPanel extends JPanel {

    private static final String MODE_HUMAN = "人机";
    private static final String MODE_PVP = "双人";

    private final GomokuGame game = new GomokuGame();
    private final GomokuAi ai = new GomokuAi();

    private final BoardView boardView = new BoardView(game, this::onBoardClicked);

    private final JLabel statusLabel = new JLabel(" ");
    private final UiKit.StoneBadge turnBadge = new UiKit.StoneBadge(Stone.BLACK, 16);
    private final JLabel turnLabel = new JLabel(" ");
    private final JLabel moveCountLabel = new JLabel(" ");
    private final JTextArea historyArea = UiKit.readOnlyArea("");
    private final JTextArea logArea = UiKit.readOnlyArea("");

    private final UiKit.Button undoButton = new UiKit.Button("悔棋", false);
    private final UiKit.Button newGameButton = new UiKit.Button("新对局", true);
    private final UiKit.Button hintButton = new UiKit.Button("提示", false);
    private final SegmentedControl modeBox = new SegmentedControl(MODE_HUMAN, MODE_PVP);
    private final SegmentedControl difficultyBox = new SegmentedControl(
            Difficulty.EASY.displayName(), Difficulty.NORMAL.displayName(), Difficulty.HARD.displayName());
    private final SegmentedControl sideBox = new SegmentedControl(
            Stone.BLACK.displayName() + "先行", Stone.WHITE.displayName() + "后行");

    /** 每次落子/悔棋/重开都自增，后台思考回来时用来丢弃过期结果。 */
    private final AtomicInteger generation = new AtomicInteger();

    private volatile boolean closed;
    private volatile boolean aiThinking;

    /** 电脑执子方；仅在人机模式下生效。 */
    private Stone aiStone = Stone.WHITE;

    public GomokuPanel() {
        super(new BorderLayout(12, 0));
        setOpaque(true);
        setBackground(Theme.BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        add(buildBoardArea(), BorderLayout.CENTER);
        add(buildSidePanel(), BorderLayout.EAST);
        wireActions();
        rebuildHistory();
        refreshView("点击棋盘落子");
    }

    /** 控件监听：按钮、模式与持子变更。全部在 EDT。 */
    private void wireActions() {
        newGameButton.addActionListener(e -> reset());
        undoButton.addActionListener(e -> undo());
        hintButton.addActionListener(e -> requestHint());

        modeBox.addSelectionListener(index -> {
            if (closed) {
                return;
            }
            generation.incrementAndGet();
            difficultyBox.setEnabled(MODE_HUMAN.equals(selectedMode()) && !aiThinking);
            sideBox.setEnabled(game.moveCount() == 0 && !aiThinking);
            refreshView("模式切换为「" + selectedMode() + "」");
        });

        sideBox.addSelectionListener(index -> {
            if (closed) {
                return;
            }
            // 只在开局前可改，避免中途换边造成状态歧义。
            if (game.moveCount() > 0) {
                showWarn("对局已开始，开新局后才能换边", null);
                return;
            }
            aiStone = sideBox.getSelectedIndex() == 0 ? Stone.WHITE : Stone.BLACK;
            refreshView("电脑执 " + aiStone.displayName());
            if (isAiTurn()) {
                requestAiMove();
            }
        });
    }

    // ---------------------------------------------------------------- 布局

    private JComponent buildBoardArea() {
        JPanel container = new JPanel(new BorderLayout());
        container.setOpaque(false);
        container.add(boardView, BorderLayout.CENTER);

        JLabel hint = UiKit.label("落子提示：悬停可预览落点，最后一手带圆点标记", Theme.font(Font.PLAIN, 11f), Theme.MUTED);
        hint.setHorizontalAlignment(JLabel.CENTER);
        hint.setBorder(BorderFactory.createEmptyBorder(6, 0, 0, 0));
        container.add(hint, BorderLayout.SOUTH);
        return container;
    }

    private JComponent buildSidePanel() {
        // 垂直堆叠：状态卡与控制卡按内容高度，信息卡占据剩余空间，
        // 不再用 BorderLayout 把控制卡拉成一大片空白。
        JPanel side = new JPanel();
        side.setLayout(new BoxLayout(side, BoxLayout.Y_AXIS));
        side.setOpaque(false);
        side.setPreferredSize(new Dimension(268, 100));

        JComponent statusCard = buildStatusCard();
        JComponent controlCard = buildControlCard();
        JComponent infoCard = buildInfoCard();

        statusCard.setAlignmentX(LEFT_ALIGNMENT);
        controlCard.setAlignmentX(LEFT_ALIGNMENT);
        infoCard.setAlignmentX(LEFT_ALIGNMENT);

        // 信息卡占满剩余高度：滚动区才能拿到真实可用空间
        infoCard.setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));

        side.add(statusCard);
        side.add(Box.createVerticalStrut(10));
        side.add(controlCard);
        side.add(Box.createVerticalStrut(10));
        side.add(infoCard);
        return side;
    }

    private JComponent buildStatusCard() {
        JPanel card = UiKit.card();
        card.setLayout(new BorderLayout(0, 8));
        card.setBackground(Theme.CARD);

        statusLabel.setFont(Theme.font(Font.BOLD, 13f));
        statusLabel.setForeground(Theme.TEXT);
        statusLabel.setBorder(BorderFactory.createEmptyBorder(2, 2, 2, 2));
        card.add(statusLabel, BorderLayout.NORTH);

        JPanel turnRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        turnRow.setOpaque(false);
        turnLabel.setFont(Theme.font(Font.PLAIN, 12f));
        turnLabel.setForeground(Theme.MUTED);
        moveCountLabel.setFont(Theme.font(Font.PLAIN, 12f));
        moveCountLabel.setForeground(Theme.MUTED);
        turnRow.add(turnBadge);
        turnRow.add(turnLabel);
        turnRow.add(Box.createHorizontalStrut(8));
        turnRow.add(moveCountLabel);
        card.add(turnRow, BorderLayout.CENTER);
        return card;
    }

    private JComponent buildControlCard() {
        JPanel card = UiKit.card();
        card.setLayout(new GridBagLayout());
        card.setBackground(Theme.CARD);

        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.insets = new Insets(0, 0, 8, 0);

        c.gridy = 0;
        card.add(UiKit.sectionLabel("对局控制"), c);

        c.gridy = 1;
        c.insets = new Insets(0, 0, 8, 0);
        JPanel actions = new JPanel(new GridBagLayout());
        actions.setOpaque(false);
        GridBagConstraints ac = new GridBagConstraints();
        ac.gridy = 0;
        ac.fill = GridBagConstraints.HORIZONTAL;

        // 新对局 / 悔棋 并排平分
        ac.gridx = 0;
        ac.gridwidth = 1;
        ac.weightx = 1;
        ac.insets = new Insets(0, 0, 6, 3);
        actions.add(newGameButton, ac);

        ac.gridx = 1;
        ac.weightx = 1;
        ac.insets = new Insets(0, 3, 6, 0);
        actions.add(undoButton, ac);

        // 提示 独占一行，不再用空占位面板（深色下会显形为空缺）
        ac.gridx = 0;
        ac.gridy = 1;
        ac.gridwidth = 2;
        ac.weightx = 1;
        ac.insets = new Insets(0, 0, 0, 0);
        actions.add(hintButton, ac);

        card.add(actions, c);

        c.gridy = 2;
        card.add(new JSeparator(), c);

        c.gridy = 3;
        c.insets = new Insets(0, 0, 4, 0);
        card.add(UiKit.sectionLabel("对局设置"), c);

        c.gridy = 4;
        card.add(labelled("模式", modeBox), c);

        c.gridy = 5;
        card.add(labelled("电脑棋力", difficultyBox), c);

        c.gridy = 6;
        card.add(labelled("我的持子", sideBox), c);

        return card;
    }

    private JComponent labelled(String label, SegmentedControl box) {
        JPanel row = new JPanel(new BorderLayout(8, 0));
        row.setOpaque(false);
        JLabel text = UiKit.label(label, Theme.font(Font.PLAIN, 12f), Theme.MUTED);
        text.setPreferredSize(new Dimension(64, 24));
        row.add(text, BorderLayout.WEST);
        box.setFont(Theme.font(Font.PLAIN, 12f));
        box.setFocusable(false);
        row.add(box, BorderLayout.CENTER);
        row.setBorder(BorderFactory.createEmptyBorder(0, 0, 6, 0));
        return row;
    }

    private JComponent buildInfoCard() {
        JPanel card = UiKit.card();
        card.setLayout(new BorderLayout(0, 6));
        card.setBackground(Theme.CARD);

        card.add(UiKit.sectionLabel("对局信息"), BorderLayout.NORTH);

        JPanel columns = new JPanel(new CardLayout());
        columns.setOpaque(false);

        historyArea.setRows(4);
        logArea.setRows(4);

        CardLayout cards = (CardLayout) columns.getLayout();
        columns.add(scrolled(historyArea), "history");
        columns.add(scrolled(logArea), "log");
        card.add(columns, BorderLayout.CENTER);

        final String[] showing = {"history"};
        UiKit.Button toggle = new UiKit.Button("查看提示日志", false);
        toggle.addActionListener(e -> {
            if ("history".equals(showing[0])) {
                showing[0] = "log";
                cards.show(columns, "log");
                toggle.setText("返回着法历史");
            } else {
                showing[0] = "history";
                cards.show(columns, "history");
                toggle.setText("查看提示日志");
            }
        });
        card.add(toggle, BorderLayout.SOUTH);

        logArea.setText("提示与错误会记录在这里。\n");
        return card;
    }

    /**
     * 浅色滚动区。宿主的 Darcula LAF 会给 JScrollPane 画深色粗边框，
     * 与浅色卡片割裂，因此这里显式换成自绘的 1px 圆角细边，并统一视口与文本域背景。
     */
    private JComponent scrolled(JTextArea area) {
        JScrollPane pane = new JScrollPane(area);
        pane.setBorder(BorderFactory.createEmptyBorder());
        pane.setViewportBorder(BorderFactory.createEmptyBorder());
        pane.setBackground(Theme.CARD);
        pane.setOpaque(true);
        pane.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        pane.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED);
        pane.getViewport().setBackground(Theme.CARD);
        pane.getViewport().setOpaque(true);
        UiKit.applyThemedScrollBar(pane.getVerticalScrollBar());

        // 外层再包一层圆角细边，作为可见的输入区边框
        JPanel framed = new JPanel(new BorderLayout());
        framed.setOpaque(true);
        framed.setBackground(Theme.CARD);
        framed.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Theme.BORDER, 1),
                BorderFactory.createEmptyBorder(4, 6, 4, 4)));
        framed.add(pane, BorderLayout.CENTER);
        return framed;
    }

    // ------------------------------------------------------------ 生命周期

    /** 由插件在 closePanel 时调用；此后所有异步回调不得再操作 Swing。 */
    public void close() {
        closed = true;
        generation.incrementAndGet();
    }

    // ---------------------------------------------------- 同包自测驱动入口
    // 仅供 src/test 下的界面自测驱动，不对外暴露；插件入口不使用这些方法。

    BoardView boardView() {
        return boardView;
    }

    SegmentedControl modeBox() {
        return modeBox;
    }

    String statusText() {
        return statusLabel.getText();
    }

    String historyText() {
        return historyArea.getText();
    }

    String logText() {
        return logArea.getText();
    }

    String moveCountText() {
        return moveCountLabel.getText();
    }

    boolean isAiThinking() {
        return aiThinking;
    }

    // -------------------------------------------------------------- 交互

    private void onBoardClicked(BoardPoint point) {
        if (closed || aiThinking) {
            return;
        }
        if (isAiTurn()) {
            showWarn("现在是电脑回合，请稍候", point);
            return;
        }
        play(point);
    }

    private void play(BoardPoint point) {
        GameResult result;
        try {
            result = game.play(point.col(), point.row());
        } catch (IllegalStateException | IllegalArgumentException e) {
            showWarn(e.getMessage(), point);
            return;
        }

        boardView.setLastMove(point);
        refreshView(describeSituation(result, point));
        rebuildHistory();
        if (result.isOver()) {
            appendLog(result.describe());
        }

        if (!result.isOver() && isAiTurn()) {
            requestAiMove();
        }
    }

    private String describeSituation(GameResult result, BoardPoint point) {
        if (result.isOver()) {
            return result.describe();
        }
        return game.turn().displayName() + "行棋（" + BoardNotation.of(point.col(), point.row()) + "）";
    }

    private void undo() {
        if (closed) {
            return;
        }
        if (aiThinking) {
            showWarn("电脑正在思考，请稍候再悔棋", null);
            return;
        }
        Optional<BoardPoint> undone = game.undo();
        if (!undone.isPresent()) {
            showWarn("还没有可悔的棋", null);
            return;
        }
        generation.incrementAndGet();

        // 人机模式下若悔棋后轮到电脑，再退一手，保证回到玩家回合。
        if (MODE_HUMAN.equals(selectedMode()) && isAiTurn()) {
            Optional<BoardPoint> extra = game.undo();
            extra.ifPresent(ignored -> appendLog("同时撤销电脑的一手"));
        }

        BoardPoint last = game.history().isEmpty()
                ? null
                : game.history().get(game.history().size() - 1);
        boardView.setLastMove(last);
        rebuildHistory();
        refreshView("已悔棋，轮到 " + game.turn().displayName());
    }

    private void reset() {
        if (closed) {
            return;
        }
        generation.incrementAndGet();
        aiThinking = false;
        game.reset();
        boardView.setLastMove(null);
        rebuildHistory();
        refreshView("新对局开始，黑棋先行");
        appendLog("开始新对局");
        if (isAiTurn()) {
            requestAiMove();
        }
    }

    private void requestHint() {
        if (closed || aiThinking) {
            return;
        }
        if (game.isOver()) {
            showWarn("对局已结束，先开新局", null);
            return;
        }
        BoardPoint suggestion = ai.chooseMove(game.board(), game.turn(), Difficulty.HARD);
        showInfo("建议落子：" + BoardNotation.of(suggestion.col(), suggestion.row()));
        boardView.setRejected(suggestion);
        appendLog("提示：" + BoardNotation.of(suggestion.col(), suggestion.row()));
    }

    // ---------------------------------------------------------- 电脑思考

    private boolean isAiTurn() {
        return MODE_HUMAN.equals(selectedMode())
                && !game.isOver()
                && game.turn() == aiStone;
    }

    private Difficulty selectedDifficulty() {
        int index = difficultyBox.getSelectedIndex();
        Difficulty[] values = Difficulty.values();
        return index >= 0 && index < values.length ? values[index] : Difficulty.NORMAL;
    }

    private String selectedMode() {
        return modeBox.getSelectedItem();
    }

    private void requestAiMove() {
        final int token = generation.incrementAndGet();
        final Stone self = game.turn();
        final Difficulty difficulty = selectedDifficulty();
        // 快照棋盘后再进后台：AI 在副本上试算，不碰 EDT 正在使用的真实棋盘。
        final gomoku.game.Board snapshot = game.board().copy();

        aiThinking = true;
        refreshView(self.displayName() + "（电脑）思考中…");

        Thread worker = new Thread(() -> {
            BoardPoint chosen;
            try {
                chosen = ai.chooseMove(snapshot, self, difficulty);
            } catch (RuntimeException e) {
                SwingUtilities.invokeLater(() -> {
                    if (closed || token != generation.get()) {
                        return;
                    }
                    aiThinking = false;
                    showWarn("电脑未能选出落点：" + e.getMessage(), null);
                    refreshView("电脑回合失败，可悔棋或开新局");
                });
                return;
            }
            BoardPoint decision = chosen;
            SwingUtilities.invokeLater(() -> {
                if (closed || token != generation.get()) {
                    return;
                }
                aiThinking = false;
                play(decision);
            });
        }, "gomoku-ai");
        worker.setDaemon(true);
        worker.start();
    }

    // -------------------------------------------------------------- 刷新

    /**
     * 统一刷新：状态行、轮次徽标、落子数、按钮可用性。
     * 状态行是唯一保证可见的反馈通道，任何失败都必须先写这里。
     */
    private void refreshView(String status) {
        statusLabel.setText(status);
        turnBadge.setStone(game.turn());
        boolean over = game.isOver();
        turnLabel.setText(over ? "—" : game.turn().displayName() + "行棋");
        moveCountLabel.setText("共 " + game.moveCount() + " 手");
        undoButton.setEnabled(game.moveCount() > 0 && !aiThinking);
        newGameButton.setEnabled(!aiThinking);
        hintButton.setEnabled(!over && !aiThinking);
        modeBox.setEnabled(!aiThinking);
        difficultyBox.setEnabled(!aiThinking && MODE_HUMAN.equals(selectedMode()));
        sideBox.setEnabled(!aiThinking && game.moveCount() == 0);
        setStatusColor(over && game.result().isWin() ? Theme.OK : Theme.TEXT);
    }

    private void setStatusColor(Color color) {
        statusLabel.setForeground(color);
    }

    private void rebuildHistory() {
        StringBuilder text = new StringBuilder();
        List<BoardPoint> moves = game.history();
        for (int i = 0; i < moves.size(); i++) {
            BoardPoint move = moves.get(i);
            Stone mover = i % 2 == 0 ? Stone.BLACK : Stone.WHITE;
            text.append(String.format("%2d. %s %s%n", i + 1, mover.displayName(),
                    BoardNotation.of(move.col(), move.row())));
        }
        historyArea.setText(text.length() == 0 ? "尚未落子" : text.toString());
        historyArea.setCaretPosition(0);
    }

    private void showWarn(String message, BoardPoint point) {
        refreshView(message == null ? "操作未能执行" : message);
        setStatusColor(Theme.ERROR);
        if (point != null) {
            boardView.setRejected(point);
        }
        appendLog("✗ " + message);
    }

    private void showInfo(String message) {
        refreshView(message);
        setStatusColor(Theme.ACCENT_DARK);
    }

    private void appendLog(String message) {
        String existing = logArea.getText();
        StringBuilder text = new StringBuilder(existing == null ? "" : existing);
        if (text.length() > 0) {
            text.append('\n');
        }
        text.append(message);
        // 限长，避免长期使用无限增长
        String joined = text.toString();
        if (joined.length() > 4000) {
            joined = joined.substring(joined.length() - 4000);
        }
        logArea.setText(joined);
        logArea.setCaretPosition(joined.length());
    }
}