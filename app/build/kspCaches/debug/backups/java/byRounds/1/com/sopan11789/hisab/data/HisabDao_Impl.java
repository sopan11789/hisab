package com.sopan11789.hisab.data;

import android.database.Cursor;
import android.os.CancellationSignal;
import androidx.annotation.NonNull;
import androidx.room.CoroutinesRoom;
import androidx.room.EntityDeletionOrUpdateAdapter;
import androidx.room.EntityInsertionAdapter;
import androidx.room.EntityUpsertionAdapter;
import androidx.room.RoomDatabase;
import androidx.room.RoomSQLiteQuery;
import androidx.room.SharedSQLiteStatement;
import androidx.room.util.CursorUtil;
import androidx.room.util.DBUtil;
import androidx.sqlite.db.SupportSQLiteStatement;
import java.lang.Class;
import java.lang.Double;
import java.lang.Exception;
import java.lang.IllegalArgumentException;
import java.lang.Integer;
import java.lang.Long;
import java.lang.Object;
import java.lang.Override;
import java.lang.String;
import java.lang.SuppressWarnings;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import javax.annotation.processing.Generated;
import kotlin.Unit;
import kotlin.coroutines.Continuation;
import kotlinx.coroutines.flow.Flow;

@Generated("androidx.room.RoomProcessor")
@SuppressWarnings({"unchecked", "deprecation"})
public final class HisabDao_Impl implements HisabDao {
  private final RoomDatabase __db;

  private final EntityInsertionAdapter<TransactionEntity> __insertionAdapterOfTransactionEntity;

  private final EntityDeletionOrUpdateAdapter<TransactionEntity> __deletionAdapterOfTransactionEntity;

  private final EntityDeletionOrUpdateAdapter<TransactionEntity> __updateAdapterOfTransactionEntity;

  private final SharedSQLiteStatement __preparedStmtOfClearAllTransactions;

  private final SharedSQLiteStatement __preparedStmtOfClearAllSubscriptions;

  private final SharedSQLiteStatement __preparedStmtOfRemoveSubscription;

  private final EntityUpsertionAdapter<SubscriptionEntity> __upsertionAdapterOfSubscriptionEntity;

  public HisabDao_Impl(@NonNull final RoomDatabase __db) {
    this.__db = __db;
    this.__insertionAdapterOfTransactionEntity = new EntityInsertionAdapter<TransactionEntity>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "INSERT OR IGNORE INTO `transactions` (`id`,`amount`,`merchant`,`normalizedKey`,`type`,`category`,`sourceApp`,`rawSnippet`,`timestamp`,`dedupHash`,`isSubscription`) VALUES (nullif(?, 0),?,?,?,?,?,?,?,?,?,?)";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final TransactionEntity entity) {
        statement.bindLong(1, entity.getId());
        statement.bindDouble(2, entity.getAmount());
        statement.bindString(3, entity.getMerchant());
        statement.bindString(4, entity.getNormalizedKey());
        statement.bindString(5, __TxType_enumToString(entity.getType()));
        statement.bindString(6, __TxCategory_enumToString(entity.getCategory()));
        statement.bindString(7, entity.getSourceApp());
        statement.bindString(8, entity.getRawSnippet());
        statement.bindLong(9, entity.getTimestamp());
        statement.bindString(10, entity.getDedupHash());
        final int _tmp = entity.isSubscription() ? 1 : 0;
        statement.bindLong(11, _tmp);
      }
    };
    this.__deletionAdapterOfTransactionEntity = new EntityDeletionOrUpdateAdapter<TransactionEntity>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "DELETE FROM `transactions` WHERE `id` = ?";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final TransactionEntity entity) {
        statement.bindLong(1, entity.getId());
      }
    };
    this.__updateAdapterOfTransactionEntity = new EntityDeletionOrUpdateAdapter<TransactionEntity>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "UPDATE OR ABORT `transactions` SET `id` = ?,`amount` = ?,`merchant` = ?,`normalizedKey` = ?,`type` = ?,`category` = ?,`sourceApp` = ?,`rawSnippet` = ?,`timestamp` = ?,`dedupHash` = ?,`isSubscription` = ? WHERE `id` = ?";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final TransactionEntity entity) {
        statement.bindLong(1, entity.getId());
        statement.bindDouble(2, entity.getAmount());
        statement.bindString(3, entity.getMerchant());
        statement.bindString(4, entity.getNormalizedKey());
        statement.bindString(5, __TxType_enumToString(entity.getType()));
        statement.bindString(6, __TxCategory_enumToString(entity.getCategory()));
        statement.bindString(7, entity.getSourceApp());
        statement.bindString(8, entity.getRawSnippet());
        statement.bindLong(9, entity.getTimestamp());
        statement.bindString(10, entity.getDedupHash());
        final int _tmp = entity.isSubscription() ? 1 : 0;
        statement.bindLong(11, _tmp);
        statement.bindLong(12, entity.getId());
      }
    };
    this.__preparedStmtOfClearAllTransactions = new SharedSQLiteStatement(__db) {
      @Override
      @NonNull
      public String createQuery() {
        final String _query = "DELETE FROM transactions";
        return _query;
      }
    };
    this.__preparedStmtOfClearAllSubscriptions = new SharedSQLiteStatement(__db) {
      @Override
      @NonNull
      public String createQuery() {
        final String _query = "DELETE FROM subscriptions";
        return _query;
      }
    };
    this.__preparedStmtOfRemoveSubscription = new SharedSQLiteStatement(__db) {
      @Override
      @NonNull
      public String createQuery() {
        final String _query = "DELETE FROM subscriptions WHERE normalizedMerchant = ?";
        return _query;
      }
    };
    this.__upsertionAdapterOfSubscriptionEntity = new EntityUpsertionAdapter<SubscriptionEntity>(new EntityInsertionAdapter<SubscriptionEntity>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "INSERT INTO `subscriptions` (`normalizedMerchant`,`displayName`,`amount`,`lastChargedAt`,`nextExpectedAt`,`cycleDays`,`isActive`) VALUES (?,?,?,?,?,?,?)";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final SubscriptionEntity entity) {
        statement.bindString(1, entity.getNormalizedMerchant());
        statement.bindString(2, entity.getDisplayName());
        statement.bindDouble(3, entity.getAmount());
        statement.bindLong(4, entity.getLastChargedAt());
        statement.bindLong(5, entity.getNextExpectedAt());
        statement.bindLong(6, entity.getCycleDays());
        final int _tmp = entity.isActive() ? 1 : 0;
        statement.bindLong(7, _tmp);
      }
    }, new EntityDeletionOrUpdateAdapter<SubscriptionEntity>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "UPDATE `subscriptions` SET `normalizedMerchant` = ?,`displayName` = ?,`amount` = ?,`lastChargedAt` = ?,`nextExpectedAt` = ?,`cycleDays` = ?,`isActive` = ? WHERE `normalizedMerchant` = ?";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final SubscriptionEntity entity) {
        statement.bindString(1, entity.getNormalizedMerchant());
        statement.bindString(2, entity.getDisplayName());
        statement.bindDouble(3, entity.getAmount());
        statement.bindLong(4, entity.getLastChargedAt());
        statement.bindLong(5, entity.getNextExpectedAt());
        statement.bindLong(6, entity.getCycleDays());
        final int _tmp = entity.isActive() ? 1 : 0;
        statement.bindLong(7, _tmp);
        statement.bindString(8, entity.getNormalizedMerchant());
      }
    });
  }

  @Override
  public Object insertTransactionIgnoreDuplicate(final TransactionEntity tx,
      final Continuation<? super Long> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Long>() {
      @Override
      @NonNull
      public Long call() throws Exception {
        __db.beginTransaction();
        try {
          final Long _result = __insertionAdapterOfTransactionEntity.insertAndReturnId(tx);
          __db.setTransactionSuccessful();
          return _result;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object deleteTransaction(final TransactionEntity tx,
      final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        __db.beginTransaction();
        try {
          __deletionAdapterOfTransactionEntity.handle(tx);
          __db.setTransactionSuccessful();
          return Unit.INSTANCE;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object updateTransaction(final TransactionEntity tx,
      final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        __db.beginTransaction();
        try {
          __updateAdapterOfTransactionEntity.handle(tx);
          __db.setTransactionSuccessful();
          return Unit.INSTANCE;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object clearAllTransactions(final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        final SupportSQLiteStatement _stmt = __preparedStmtOfClearAllTransactions.acquire();
        try {
          __db.beginTransaction();
          try {
            _stmt.executeUpdateDelete();
            __db.setTransactionSuccessful();
            return Unit.INSTANCE;
          } finally {
            __db.endTransaction();
          }
        } finally {
          __preparedStmtOfClearAllTransactions.release(_stmt);
        }
      }
    }, $completion);
  }

  @Override
  public Object clearAllSubscriptions(final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        final SupportSQLiteStatement _stmt = __preparedStmtOfClearAllSubscriptions.acquire();
        try {
          __db.beginTransaction();
          try {
            _stmt.executeUpdateDelete();
            __db.setTransactionSuccessful();
            return Unit.INSTANCE;
          } finally {
            __db.endTransaction();
          }
        } finally {
          __preparedStmtOfClearAllSubscriptions.release(_stmt);
        }
      }
    }, $completion);
  }

  @Override
  public Object removeSubscription(final String key, final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        final SupportSQLiteStatement _stmt = __preparedStmtOfRemoveSubscription.acquire();
        int _argIndex = 1;
        _stmt.bindString(_argIndex, key);
        try {
          __db.beginTransaction();
          try {
            _stmt.executeUpdateDelete();
            __db.setTransactionSuccessful();
            return Unit.INSTANCE;
          } finally {
            __db.endTransaction();
          }
        } finally {
          __preparedStmtOfRemoveSubscription.release(_stmt);
        }
      }
    }, $completion);
  }

  @Override
  public Object upsertSubscription(final SubscriptionEntity sub,
      final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        __db.beginTransaction();
        try {
          __upsertionAdapterOfSubscriptionEntity.upsert(sub);
          __db.setTransactionSuccessful();
          return Unit.INSTANCE;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Flow<List<TransactionEntity>> observeTransactionsByTypeInRange(final TxType txType,
      final long startMs, final long endMs) {
    final String _sql = "SELECT * FROM transactions WHERE type = ? AND timestamp >= ? AND timestamp < ? ORDER BY timestamp DESC";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 3);
    int _argIndex = 1;
    _statement.bindString(_argIndex, __TxType_enumToString(txType));
    _argIndex = 2;
    _statement.bindLong(_argIndex, startMs);
    _argIndex = 3;
    _statement.bindLong(_argIndex, endMs);
    return CoroutinesRoom.createFlow(__db, false, new String[] {"transactions"}, new Callable<List<TransactionEntity>>() {
      @Override
      @NonNull
      public List<TransactionEntity> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfAmount = CursorUtil.getColumnIndexOrThrow(_cursor, "amount");
          final int _cursorIndexOfMerchant = CursorUtil.getColumnIndexOrThrow(_cursor, "merchant");
          final int _cursorIndexOfNormalizedKey = CursorUtil.getColumnIndexOrThrow(_cursor, "normalizedKey");
          final int _cursorIndexOfType = CursorUtil.getColumnIndexOrThrow(_cursor, "type");
          final int _cursorIndexOfCategory = CursorUtil.getColumnIndexOrThrow(_cursor, "category");
          final int _cursorIndexOfSourceApp = CursorUtil.getColumnIndexOrThrow(_cursor, "sourceApp");
          final int _cursorIndexOfRawSnippet = CursorUtil.getColumnIndexOrThrow(_cursor, "rawSnippet");
          final int _cursorIndexOfTimestamp = CursorUtil.getColumnIndexOrThrow(_cursor, "timestamp");
          final int _cursorIndexOfDedupHash = CursorUtil.getColumnIndexOrThrow(_cursor, "dedupHash");
          final int _cursorIndexOfIsSubscription = CursorUtil.getColumnIndexOrThrow(_cursor, "isSubscription");
          final List<TransactionEntity> _result = new ArrayList<TransactionEntity>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final TransactionEntity _item;
            final long _tmpId;
            _tmpId = _cursor.getLong(_cursorIndexOfId);
            final double _tmpAmount;
            _tmpAmount = _cursor.getDouble(_cursorIndexOfAmount);
            final String _tmpMerchant;
            _tmpMerchant = _cursor.getString(_cursorIndexOfMerchant);
            final String _tmpNormalizedKey;
            _tmpNormalizedKey = _cursor.getString(_cursorIndexOfNormalizedKey);
            final TxType _tmpType;
            _tmpType = __TxType_stringToEnum(_cursor.getString(_cursorIndexOfType));
            final TxCategory _tmpCategory;
            _tmpCategory = __TxCategory_stringToEnum(_cursor.getString(_cursorIndexOfCategory));
            final String _tmpSourceApp;
            _tmpSourceApp = _cursor.getString(_cursorIndexOfSourceApp);
            final String _tmpRawSnippet;
            _tmpRawSnippet = _cursor.getString(_cursorIndexOfRawSnippet);
            final long _tmpTimestamp;
            _tmpTimestamp = _cursor.getLong(_cursorIndexOfTimestamp);
            final String _tmpDedupHash;
            _tmpDedupHash = _cursor.getString(_cursorIndexOfDedupHash);
            final boolean _tmpIsSubscription;
            final int _tmp;
            _tmp = _cursor.getInt(_cursorIndexOfIsSubscription);
            _tmpIsSubscription = _tmp != 0;
            _item = new TransactionEntity(_tmpId,_tmpAmount,_tmpMerchant,_tmpNormalizedKey,_tmpType,_tmpCategory,_tmpSourceApp,_tmpRawSnippet,_tmpTimestamp,_tmpDedupHash,_tmpIsSubscription);
            _result.add(_item);
          }
          return _result;
        } finally {
          _cursor.close();
        }
      }

      @Override
      protected void finalize() {
        _statement.release();
      }
    });
  }

  @Override
  public Flow<Double> observeTodaySpendOnly(final long startOfDay) {
    final String _sql = "SELECT COALESCE(SUM(amount), 0.0) FROM transactions WHERE type = 'DEBIT' AND timestamp >= ?";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 1);
    int _argIndex = 1;
    _statement.bindLong(_argIndex, startOfDay);
    return CoroutinesRoom.createFlow(__db, false, new String[] {"transactions"}, new Callable<Double>() {
      @Override
      @NonNull
      public Double call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final Double _result;
          if (_cursor.moveToFirst()) {
            final double _tmp;
            _tmp = _cursor.getDouble(0);
            _result = _tmp;
          } else {
            _result = 0.0;
          }
          return _result;
        } finally {
          _cursor.close();
        }
      }

      @Override
      protected void finalize() {
        _statement.release();
      }
    });
  }

  @Override
  public Flow<Double> observeMonthTotalByTypeInRange(final TxType txType, final long startMs,
      final long endMs) {
    final String _sql = "SELECT COALESCE(SUM(amount), 0.0) FROM transactions WHERE type = ? AND timestamp >= ? AND timestamp < ?";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 3);
    int _argIndex = 1;
    _statement.bindString(_argIndex, __TxType_enumToString(txType));
    _argIndex = 2;
    _statement.bindLong(_argIndex, startMs);
    _argIndex = 3;
    _statement.bindLong(_argIndex, endMs);
    return CoroutinesRoom.createFlow(__db, false, new String[] {"transactions"}, new Callable<Double>() {
      @Override
      @NonNull
      public Double call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final Double _result;
          if (_cursor.moveToFirst()) {
            final double _tmp;
            _tmp = _cursor.getDouble(0);
            _result = _tmp;
          } else {
            _result = 0.0;
          }
          return _result;
        } finally {
          _cursor.close();
        }
      }

      @Override
      protected void finalize() {
        _statement.release();
      }
    });
  }

  @Override
  public Flow<Double> observeMonthInvestedInRange(final long startMs, final long endMs) {
    final String _sql = "SELECT COALESCE(SUM(amount), 0.0) FROM transactions WHERE type = 'DEBIT' AND category IN ('SHARES_MF', 'INVESTMENT') AND timestamp >= ? AND timestamp < ?";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 2);
    int _argIndex = 1;
    _statement.bindLong(_argIndex, startMs);
    _argIndex = 2;
    _statement.bindLong(_argIndex, endMs);
    return CoroutinesRoom.createFlow(__db, false, new String[] {"transactions"}, new Callable<Double>() {
      @Override
      @NonNull
      public Double call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final Double _result;
          if (_cursor.moveToFirst()) {
            final double _tmp;
            _tmp = _cursor.getDouble(0);
            _result = _tmp;
          } else {
            _result = 0.0;
          }
          return _result;
        } finally {
          _cursor.close();
        }
      }

      @Override
      protected void finalize() {
        _statement.release();
      }
    });
  }

  @Override
  public Flow<List<CategoryTotal>> observeCategoryTotalsByTypeInRange(final TxType txType,
      final long startMs, final long endMs) {
    final String _sql = "SELECT category, SUM(amount) as total FROM transactions WHERE type = ? AND timestamp >= ? AND timestamp < ? GROUP BY category ORDER BY total DESC";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 3);
    int _argIndex = 1;
    _statement.bindString(_argIndex, __TxType_enumToString(txType));
    _argIndex = 2;
    _statement.bindLong(_argIndex, startMs);
    _argIndex = 3;
    _statement.bindLong(_argIndex, endMs);
    return CoroutinesRoom.createFlow(__db, false, new String[] {"transactions"}, new Callable<List<CategoryTotal>>() {
      @Override
      @NonNull
      public List<CategoryTotal> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfCategory = 0;
          final int _cursorIndexOfTotal = 1;
          final List<CategoryTotal> _result = new ArrayList<CategoryTotal>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final CategoryTotal _item;
            final TxCategory _tmpCategory;
            _tmpCategory = __TxCategory_stringToEnum(_cursor.getString(_cursorIndexOfCategory));
            final double _tmpTotal;
            _tmpTotal = _cursor.getDouble(_cursorIndexOfTotal);
            _item = new CategoryTotal(_tmpCategory,_tmpTotal);
            _result.add(_item);
          }
          return _result;
        } finally {
          _cursor.close();
        }
      }

      @Override
      protected void finalize() {
        _statement.release();
      }
    });
  }

  @Override
  public Object countMatchingMerchantDebits(final String merchant, final double minAmt,
      final double maxAmt, final Continuation<? super Integer> $completion) {
    final String _sql = "SELECT COUNT(*) FROM transactions WHERE type = 'DEBIT' AND normalizedKey = ? AND amount BETWEEN ? AND ?";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 3);
    int _argIndex = 1;
    _statement.bindString(_argIndex, merchant);
    _argIndex = 2;
    _statement.bindDouble(_argIndex, minAmt);
    _argIndex = 3;
    _statement.bindDouble(_argIndex, maxAmt);
    final CancellationSignal _cancellationSignal = DBUtil.createCancellationSignal();
    return CoroutinesRoom.execute(__db, false, _cancellationSignal, new Callable<Integer>() {
      @Override
      @NonNull
      public Integer call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final Integer _result;
          if (_cursor.moveToFirst()) {
            final int _tmp;
            _tmp = _cursor.getInt(0);
            _result = _tmp;
          } else {
            _result = 0;
          }
          return _result;
        } finally {
          _cursor.close();
          _statement.release();
        }
      }
    }, $completion);
  }

  @Override
  public Flow<List<SubscriptionEntity>> observeActiveSubscriptions() {
    final String _sql = "SELECT * FROM subscriptions WHERE isActive = 1 ORDER BY nextExpectedAt ASC";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 0);
    return CoroutinesRoom.createFlow(__db, false, new String[] {"subscriptions"}, new Callable<List<SubscriptionEntity>>() {
      @Override
      @NonNull
      public List<SubscriptionEntity> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfNormalizedMerchant = CursorUtil.getColumnIndexOrThrow(_cursor, "normalizedMerchant");
          final int _cursorIndexOfDisplayName = CursorUtil.getColumnIndexOrThrow(_cursor, "displayName");
          final int _cursorIndexOfAmount = CursorUtil.getColumnIndexOrThrow(_cursor, "amount");
          final int _cursorIndexOfLastChargedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "lastChargedAt");
          final int _cursorIndexOfNextExpectedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "nextExpectedAt");
          final int _cursorIndexOfCycleDays = CursorUtil.getColumnIndexOrThrow(_cursor, "cycleDays");
          final int _cursorIndexOfIsActive = CursorUtil.getColumnIndexOrThrow(_cursor, "isActive");
          final List<SubscriptionEntity> _result = new ArrayList<SubscriptionEntity>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final SubscriptionEntity _item;
            final String _tmpNormalizedMerchant;
            _tmpNormalizedMerchant = _cursor.getString(_cursorIndexOfNormalizedMerchant);
            final String _tmpDisplayName;
            _tmpDisplayName = _cursor.getString(_cursorIndexOfDisplayName);
            final double _tmpAmount;
            _tmpAmount = _cursor.getDouble(_cursorIndexOfAmount);
            final long _tmpLastChargedAt;
            _tmpLastChargedAt = _cursor.getLong(_cursorIndexOfLastChargedAt);
            final long _tmpNextExpectedAt;
            _tmpNextExpectedAt = _cursor.getLong(_cursorIndexOfNextExpectedAt);
            final int _tmpCycleDays;
            _tmpCycleDays = _cursor.getInt(_cursorIndexOfCycleDays);
            final boolean _tmpIsActive;
            final int _tmp;
            _tmp = _cursor.getInt(_cursorIndexOfIsActive);
            _tmpIsActive = _tmp != 0;
            _item = new SubscriptionEntity(_tmpNormalizedMerchant,_tmpDisplayName,_tmpAmount,_tmpLastChargedAt,_tmpNextExpectedAt,_tmpCycleDays,_tmpIsActive);
            _result.add(_item);
          }
          return _result;
        } finally {
          _cursor.close();
        }
      }

      @Override
      protected void finalize() {
        _statement.release();
      }
    });
  }

  @NonNull
  public static List<Class<?>> getRequiredConverters() {
    return Collections.emptyList();
  }

  private String __TxType_enumToString(@NonNull final TxType _value) {
    switch (_value) {
      case DEBIT: return "DEBIT";
      case CREDIT: return "CREDIT";
      case SELF_TRANSFER: return "SELF_TRANSFER";
      default: throw new IllegalArgumentException("Can't convert enum to string, unknown enum value: " + _value);
    }
  }

  private String __TxCategory_enumToString(@NonNull final TxCategory _value) {
    switch (_value) {
      case GROCERIES: return "GROCERIES";
      case FOOD: return "FOOD";
      case FUN: return "FUN";
      case TRAVEL: return "TRAVEL";
      case SHOPPING: return "SHOPPING";
      case BILLS: return "BILLS";
      case EDUCATION: return "EDUCATION";
      case HEALTH: return "HEALTH";
      case SUBSCRIPTION: return "SUBSCRIPTION";
      case EMI: return "EMI";
      case INVESTMENT: return "INVESTMENT";
      case SHARES_MF: return "SHARES_MF";
      case OTHER: return "OTHER";
      default: throw new IllegalArgumentException("Can't convert enum to string, unknown enum value: " + _value);
    }
  }

  private TxType __TxType_stringToEnum(@NonNull final String _value) {
    switch (_value) {
      case "DEBIT": return TxType.DEBIT;
      case "CREDIT": return TxType.CREDIT;
      case "SELF_TRANSFER": return TxType.SELF_TRANSFER;
      default: throw new IllegalArgumentException("Can't convert value to enum, unknown value: " + _value);
    }
  }

  private TxCategory __TxCategory_stringToEnum(@NonNull final String _value) {
    switch (_value) {
      case "GROCERIES": return TxCategory.GROCERIES;
      case "FOOD": return TxCategory.FOOD;
      case "FUN": return TxCategory.FUN;
      case "TRAVEL": return TxCategory.TRAVEL;
      case "SHOPPING": return TxCategory.SHOPPING;
      case "BILLS": return TxCategory.BILLS;
      case "EDUCATION": return TxCategory.EDUCATION;
      case "HEALTH": return TxCategory.HEALTH;
      case "SUBSCRIPTION": return TxCategory.SUBSCRIPTION;
      case "EMI": return TxCategory.EMI;
      case "INVESTMENT": return TxCategory.INVESTMENT;
      case "SHARES_MF": return TxCategory.SHARES_MF;
      case "OTHER": return TxCategory.OTHER;
      default: throw new IllegalArgumentException("Can't convert value to enum, unknown value: " + _value);
    }
  }
}
