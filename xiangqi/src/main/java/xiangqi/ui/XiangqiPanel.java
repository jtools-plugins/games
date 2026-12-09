package xiangqi.ui;

import xiangqi.ai.Difficulty;
import xiangqi.ai.Search;
import xiangqi.game.Attacks;
import xiangqi.game.Board;
import xiangqi.game.Move;
import xiangqi.game.Piece;
import xiangqi.game.Position;
import xiangqi.game.Side;
import xiangqi.game.XiangqiGame;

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
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 中国象棋面板：棋盘在左，控制与信息在右。
 *
 * <p>所有状态变更集中在本类；棋盘只回抛「点了哪个格点」。
 * AI 在后台线程搜索棋盘副本，结果回到 EDT 前先校验面板是否已关闭、
 * 以及搜索序号是否仍有效——避免关闭面板或用户抢先落子后旧结果覆盖新状态。</p>
 */
public final class XiangqiPanel extends JPanel {

    private final XiangqiGame game = new XiangqiGame();

    private final BoardView boardView = new BoardView(game, this::onPointClicked);

    private final JLabel statusLabel = new JLabel(" ");
    private final UiKit.SideBadge sideBadge = new UiKit.SideBadge(Side.RED, 18);
    private final JLabel turnLabel = new JLabel(" ");
    private final JLabel moveCountLabel = new JLabel(" ");
    private final JTextArea historyArea = UiKit.readOnlyArea("");
    private final JTextArea logArea = UiKit.readOnlyArea("提示与错误会记录在这里。\n");

    private final UiKit.Button newGameButton = new UiKit.Button("新对局", true);
    private final UiKit.Button undoButton = new UiKit.Button("悔棋", false);
    private final UiKit.Button hintButton = new UiKit.Button("提示", false);
    private final SegmentedControl difficultyBox = new SegmentedControl(
            Difficulty.EASY.displayName(), Difficulty.NORMAL.displayName(), Difficulty.HARD.displayName());

    /** 每次落子/悔棋/重开都自增，后台搜索结果回来时用来丢弃过期结果。 */
    private final AtomicInteger generation = new AtomicInteger();

    private volatile boolean closed;
    private volatile boolean aiThinking;

    /** 电脑执黑（玩家执红）。 */
    private Side aiSide = Side.BLACK;

    /** 当前选中的起子点；null 表示未选中。 */
    private Position selected;

    private Difficulty difficulty = Difficulty.NORMAL;

    public XiangqiPanel() {
        super(new BorderLayout(12, 0));
        setOpaque(true);
        setBackground(Theme.BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        add(buildBoardArea(), BorderLayout.CENTER);
        add(buildSidePanel(), BorderLayout.EAST);

        wireActions();
        rebuildHistory();
        refreshView("点击红方棋子开始对局");
    }

    // ---------------------------------------------------------------- 布局

    private JComponent buildBoardArea() {
        JPanel container = new JPanel(new BorderLayout());
        container.setOpaque(false);
        container.add(boardView, BorderLayout.CENTER);

        JLabel hint = UiKit.label("点击自己的棋子选中，再点绿点落子",
                Theme.font(Font.PLAIN, 11f), Theme.MUTED);
        hint.setHorizontalAlignment(JLabel.CENTER);
        hint.setBorder(BorderFactory.createEmptyBorder(6, 0, 0, 0));
        container.add(hint, BorderLayout.SOUTH);
        return container;
    }

    private JComponent buildSidePanel() {
        JPanel side = new JPanel();
        side.setLayout(new BoxLayout(side, BoxLayout.Y_AXIS));
        side.setOpaque(false);
        side.setPreferredSize(new java.awt.Dimension(268, 100));

        JComponent statusCard = buildStatusCard();
        JComponent controlCard = buildControlCard();
        JComponent infoCard = buildInfoCard();

        statusCard.setAlignmentX(LEFT_ALIGNMENT);
        controlCard.setAlignmentX(LEFT_ALIGNMENT);
        infoCard.setAlignmentX(LEFT_ALIGNMENT);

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
        turnRow.add(sideBadge);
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
        JPanel actions = new JPanel(new GridBagLayout());
        actions.setOpaque(false);
        GridBagConstraints ac = new GridBagConstraints();
        ac.gridy = 0;
        ac.fill = GridBagConstraints.HORIZONTAL;

        ac.gridx = 0;
        ac.weightx = 1;
        ac.insets = new Insets(0, 0, 6, 3);
        actions.add(newGameButton, ac);

        ac.gridx = 1;
        ac.weightx = 1;
        ac.insets = new Insets(0, 3, 6, 0);
        actions.add(undoButton, ac);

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
        card.add(UiKit.sectionLabel("电脑棋力"), c);

        c.gridy = 4;
        card.add(difficultyBox, c);
        return card;
    }

    private JComponent buildInfoCard() {
        // 信息卡是右侧唯一需要吃掉剩余高度的卡片（对局信息区块越大越好读）
        JPanel card = UiKit.card(true);
        card.setLayout(new BorderLayout(0, 6));
        card.setBackground(Theme.CARD);

        card.add(UiKit.sectionLabel("对局信息"), BorderLayout.NORTH);

        JPanel columns = new JPanel(new CardLayout());
        columns.setOpaque(false);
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
        return card;
    }

    private JComponent scrolled(JTextArea area) {
        JScrollPane pane = new JScrollPane(area);
        pane.setBorder(BorderFactory.createEmptyBorder());
        pane.setViewportBorder(BorderFactory.createEmptyBorder());
        pane.setBackground(Theme.CARD);
        pane.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        pane.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED);
        pane.getViewport().setBackground(Theme.CARD);
        UiKit.applyThemedScrollBar(pane.getVerticalScrollBar());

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

    BoardView boardView() {
        return boardView;
    }

    SegmentedControl difficultyBox() {
        return difficultyBox;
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

    XiangqiGame game() {
        return game;
    }

    // -------------------------------------------------------------- 交互

    private void wireActions() {
        newGameButton.addActionListener(e -> reset());
        undoButton.addActionListener(e -> undo());
        hintButton.addActionListener(e -> requestHint());
        difficultyBox.addSelectionListener(index -> {
            if (closed) {
                return;
            }
            difficulty = Difficulty.values()[index];
            refreshView("电脑棋力设为「" + difficulty.displayName() + "」");
        });
    }

    /** 格点点击：两段式操作（选子 → 落子）。 */
    private void onPointClicked(Position position) {
        if (closed || aiThinking) {
            return;
        }
        if (game.isOver()) {
            showWarn("对局已结束，点「新对局」重新开始", position);
            return;
        }

        if (selected == null) {
            select(position);
            return;
        }
        if (selected.equals(position)) {
            clearSelection();
            refreshView("已取消选中");
            return;
        }

        Piece target = game.board().get(position);
        if (target != null && target.side() == game.turn()) {
            // 点自己的另一枚子：切换选中
            select(position);
            return;
        }
        playMove(selected, position);
    }

    /** 选中指定格点，并高亮它的全部合法落点。 */
    private void select(Position position) {
        Piece piece = game.board().get(position);
        if (piece == null) {
            showWarn("这里是空位，请先选自己的棋子", position);
            clearSelection();
            return;
        }
        if (piece.side() != game.turn()) {
            showWarn("现在轮到" + game.turn().displayName() + "行棋", position);
            clearSelection();
            return;
        }

        selected = position;
        boardView.setSelected(position);
        boardView.setLegalTargets(legalTargetsOf(position));
        refreshView("已选 " + piece.displayName() + " " + coord(position) + "，请选择落点");
    }

    private List<Position> legalTargetsOf(Position from) {
        List<Position> targets = new ArrayList<>();
        for (Move move : game.legalMoves()) {
            if (move.from().equals(from)) {
                targets.add(move.to());
            }
        }
        return targets;
    }

    private void clearSelection() {
        selected = null;
        boardView.setSelected(null);
        boardView.setLegalTargets(new ArrayList<>());
    }

    private void playMove(Position from, Position to) {
        XiangqiGame.Record record;
        try {
            game.play(from, to);
            record = game.history().get(game.history().size() - 1);
        } catch (IllegalStateException | IllegalArgumentException e) {
            showWarn(e.getMessage(), to);
            return;
        }

        clearSelection();
        boardView.setLastMove(record.move());
        boardView.syncPieces();
        rebuildHistory();
        updateCheckMark();

        if (game.result().isOver()) {
            refreshView(game.result().describe());
            appendLog(game.result().describe());
            return;
        }
        if (game.turnInCheck()) {
            refreshView(game.turn().displayName() + "被将军，请应将");
        } else {
            refreshView("轮到" + game.turn().displayName() + "行棋");
        }

        if (game.turn() == aiSide) {
            requestAiMove();
        }
    }

    private void undo() {
        if (closed) {
            return;
        }
        // 电脑还在搜索时点悔棋：先作废这次搜索（generation 自增让回调失效），
        // 再照常悔棋。否则玩家只能干等电脑思考结束才能悔。
        generation.incrementAndGet();
        aiThinking = false;

        Optional<XiangqiGame.Record> undone = game.undo();
        if (!undone.isPresent()) {
            showWarn("还没有可悔的棋", null);
            return;
        }

        // 人机模式下若悔棋后轮到电脑，再退一步，保证回到玩家回合
        if (game.turn() == aiSide) {
            game.undo();
        }

        if (!game.history().isEmpty()) {
            boardView.setLastMove(game.history().get(game.history().size() - 1).move());
        } else {
            boardView.setLastMove(null);
        }
        clearSelection();
        boardView.syncPieces();
        rebuildHistory();
        updateCheckMark();
        refreshView("已悔棋，轮到" + game.turn().displayName());
    }

    private void reset() {
        if (closed) {
            return;
        }
        generation.incrementAndGet();
        aiThinking = false;
        game.reset();
        selected = null;
        boardView.setSelected(null);
        boardView.setLegalTargets(new ArrayList<>());
        boardView.setLastMove(null);
        boardView.setCheckedKing(null);
        boardView.syncPieces();
        rebuildHistory();
        refreshView("新对局开始，红方先行");
        appendLog("开始新对局");
        if (game.turn() == aiSide) {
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
        Move suggestion;
        try {
            suggestion = new Search(game.board(), game.turn()).bestMove(Difficulty.NORMAL);
        } catch (IllegalStateException e) {
            showWarn("当前无合法着法：" + e.getMessage(), null);
            return;
        }
        boardView.setLegalTargets(List.of(suggestion.to()));
        boardView.setSelected(suggestion.from());
        showInfo("建议：" + suggestion.piece().displayName()
                + " " + coord(suggestion.from()) + " → " + coord(suggestion.to()));
        appendLog("提示：" + coord(suggestion.from()) + " → " + coord(suggestion.to()));
    }

    // ---------------------------------------------------------- 电脑思考

    private void requestAiMove() {
        final int token = generation.incrementAndGet();
        final Side self = game.turn();
        final Difficulty level = difficulty;
        // 快照棋盘再进后台：AI 在副本上搜索，不碰 EDT 正在使用的真实棋盘
        final Board snapshot = game.board().copy();

        aiThinking = true;
        refreshView(self.displayName() + "（电脑）思考中…");

        Thread worker = new Thread(() -> {
            Move chosen;
            try {
                chosen = new Search(snapshot, self).bestMove(level);
            } catch (RuntimeException e) {
                SwingUtilities.invokeLater(() -> {
                    if (closed || token != generation.get()) {
                        return;
                    }
                    aiThinking = false;
                    showWarn("电脑未能选出走法：" + e.getMessage(), null);
                    refreshView("电脑回合失败，可悔棋或开新局");
                });
                return;
            }
            Move decision = chosen;
            SwingUtilities.invokeLater(() -> {
                if (closed || token != generation.get()) {
                    return;
                }
                aiThinking = false;
                playMove(decision.from(), decision.to());
            });
        }, "xiangqi-ai");
        worker.setDaemon(true);
        worker.start();
    }

    // -------------------------------------------------------------- 刷新

    /**
     * 统一刷新：状态行、走子方徽标、手数、按钮可用性。
     * 状态行是唯一保证可见的反馈通道，任何失败都必须先写这里。
     */
    private void refreshView(String status) {
        statusLabel.setText(status);
        turnLabel.setText(game.isOver() ? "—" : game.turn().displayName() + "行棋");
        moveCountLabel.setText("共 " + game.halfMoveCount() + " 步");
        // 「悔棋」在电脑思考期间也可用：undo() 会先自增 generation 作废在途搜索。
        undoButton.setEnabled(game.halfMoveCount() > 0);
        // 「新对局」在电脑思考期间也可用：reset() 会自增 generation，
        // 让在途搜索的回调失效，因此不需要靠禁用按钮来保证安全。
        newGameButton.setEnabled(true);
        hintButton.setEnabled(!game.isOver() && !aiThinking);
        difficultyBox.setEnabled(!aiThinking);

        if (game.result().isOver()) {
            statusLabel.setForeground(game.result().winner() == null ? Theme.MUTED : Theme.OK);
        } else if (game.turnInCheck()) {
            statusLabel.setForeground(Theme.ERROR);
        } else {
            statusLabel.setForeground(Theme.TEXT);
        }
    }

    /** 把「轮到的一方被将军」标记到棋盘上。 */
    private void updateCheckMark() {
        if (game.turnInCheck()) {
            boardView.setCheckedKing(game.board().findKing(game.turn()));
        } else {
            boardView.setCheckedKing(null);
        }
    }

    private void rebuildHistory() {
        StringBuilder text = new StringBuilder();
        List<XiangqiGame.Record> records = game.history();
        for (int i = 0; i < records.size(); i++) {
            XiangqiGame.Record record = records.get(i);
            if (i % 2 == 0) {
                text.append(String.format("%2d. %s", i / 2 + 1, record.notation()));
            } else {
                text.append("  ").append(record.notation()).append('\n');
            }
        }
        if (text.length() > 0 && records.size() % 2 == 1) {
            text.append('\n');
        }
        historyArea.setText(text.length() == 0 ? "尚未落子" : text.toString());
        historyArea.setCaretPosition(0);
    }

    private void showWarn(String message, Position position) {
        refreshView(message == null ? "操作未能执行" : message);
        statusLabel.setForeground(Theme.ERROR);
        appendLog("✗ " + message);
    }

    private void showInfo(String message) {
        refreshView(message);
        statusLabel.setForeground(Theme.ACCENT);
    }

    private void appendLog(String message) {
        String existing = logArea.getText();
        StringBuilder text = new StringBuilder(existing == null ? "" : existing);
        if (text.length() > 0 && text.charAt(text.length() - 1) != '\n') {
            text.append('\n');
        }
        text.append(message);
        String joined = text.toString();
        if (joined.length() > 4000) {
            joined = joined.substring(joined.length() - 4000);
        }
        logArea.setText(joined);
        logArea.setCaretPosition(joined.length());
    }

    /** 坐标展示为 A1..I10，与棋盘点位标号一致。 */
    private static String coord(Position position) {
        return String.valueOf((char) ('A' + position.col())) + (position.row() + 1);
    }
}