package com.phytoncider.browse2app;

import android.annotation.SuppressLint;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

/** 사이트 순서를 끌어서 바꾸는 화면. 바꾸는 즉시 저장한다. */
public class ReorderActivity extends AppCompatActivity {

    private Config config;
    private List<Config.Profile> list;
    private Config.Profile activeRef;
    private RecyclerView recycler;
    private ItemTouchHelper helper;
    private Adapter adapter;
    private List<Config.Profile> original; // 열었을 때의 순서 (바뀌었는지 비교용)

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_reorder);
        EdgeInsets.apply(this);
        setSupportActionBar(findViewById(R.id.toolbar));
        setTitle(R.string.reorder_title);
        if (getSupportActionBar() != null) getSupportActionBar().setDisplayHomeAsUpEnabled(true);

        config = new Config(this);
        list = config.profiles();
        if (list.isEmpty()) {
            Toast.makeText(this, R.string.reorder_empty, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        activeRef = list.get(config.activeIndex());
        original = new java.util.ArrayList<>(list);

        recycler = findViewById(R.id.reorder_list);
        recycler.setLayoutManager(new LinearLayoutManager(this));
        adapter = new Adapter();
        recycler.setAdapter(adapter);

        helper = new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(
                ItemTouchHelper.UP | ItemTouchHelper.DOWN, 0) {
            @Override
            public boolean onMove(@NonNull RecyclerView rv, @NonNull RecyclerView.ViewHolder from,
                                  @NonNull RecyclerView.ViewHolder to) {
                int a = from.getBindingAdapterPosition();
                int b = to.getBindingAdapterPosition();
                if (a < 0 || b < 0) return false;
                Config.Profile p = list.remove(a);
                list.add(b, p);
                adapter.notifyItemMoved(a, b);
                return true;
            }

            @Override
            public void onSwiped(@NonNull RecyclerView.ViewHolder vh, int direction) {}

            @Override
            public void onSelectedChanged(RecyclerView.ViewHolder vh, int state) {
                super.onSelectedChanged(vh, state);
                if (state == ItemTouchHelper.ACTION_STATE_DRAG && vh != null) {
                    vh.itemView.setAlpha(0.75f);
                    vh.itemView.setElevation(12f);
                }
            }

            @Override
            public void clearView(@NonNull RecyclerView rv, @NonNull RecyclerView.ViewHolder vh) {
                super.clearView(rv, vh);
                vh.itemView.setAlpha(1f);
                vh.itemView.setElevation(0f);
                // 놓으면 번호를 다시 매긴다. (저장은 「저장」 버튼을 눌러야 된다.)
                rv.post(() -> adapter.notifyDataSetChanged());
            }
        });
        helper.attachToRecyclerView(recycler);

        findViewById(R.id.btn_reorder_save).setOnClickListener(v -> saveAndFinish());
        getOnBackPressedDispatcher().addCallback(this, new androidx.activity.OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                leave();
            }
        });
    }

    private boolean changed() {
        return !list.equals(original);
    }

    private void saveAndFinish() {
        if (changed()) {
            config.saveProfiles(list, Math.max(0, list.indexOf(activeRef)));
            Toast.makeText(this, R.string.reorder_saved, Toast.LENGTH_SHORT).show();
        }
        finish();
    }

    /** 순서가 바뀌었는데 저장하지 않았다면 확인을 받고 나간다. */
    private void leave() {
        if (!changed()) {
            finish();
            return;
        }
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle(R.string.reorder_unsaved_title)
                .setMessage(R.string.reorder_unsaved_msg)
                .setPositiveButton(R.string.btn_save, (d, w) -> saveAndFinish())
                .setNegativeButton(R.string.reorder_discard, (d, w) -> finish())
                .setNeutralButton(R.string.import_cancel, null)
                .show();
    }

    @Override
    public boolean onSupportNavigateUp() {
        leave();
        return true;
    }

    private class Adapter extends RecyclerView.Adapter<Adapter.VH> {
        class VH extends RecyclerView.ViewHolder {
            final TextView text;
            final View handle;

            @SuppressLint("ClickableViewAccessibility")
            VH(View v) {
                super(v);
                text = v.findViewById(R.id.item_text);
                handle = v.findViewById(R.id.item_handle);
                handle.setOnTouchListener((h, e) -> {
                    if (e.getActionMasked() == MotionEvent.ACTION_DOWN) helper.startDrag(this);
                    return false;
                });
            }
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_reorder, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int position) {
            Config.Profile p = list.get(position);
            String mark = p == activeRef ? "  ✓" : "";
            h.text.setText((position + 1) + ".  " + p.label() + mark + "\n      " + p.url());
        }

        @Override
        public int getItemCount() {
            return list.size();
        }
    }
}
